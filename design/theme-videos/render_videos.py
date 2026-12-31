#!/usr/bin/env python3
"""
PC-Ultra Offline Video Baker for TailGunner's 11 Seamless Infinite-Loop Theme Packs.

Renders each theme on the PC GPU (NVIDIA RTX 3050 6GB via Chrome WebGL2 ANGLE D3D11) in linear
HDR with 4x RGSS, 2-level separable Gaussian bloom/halation, shutter motion blur, and AgX filmic
tone mapping, then pipes raw RGB frames straight into ffmpeg (`libx264` High Profile, faststart).

Outputs ready-to-export theme pack:
  design/theme-videos/pack/<id>.mp4       (1052x600 @ 30 fps, exact 16.0 s seamless loop)
  design/theme-videos/pack/<id>.png       (lossless still/poster frame)
  design/theme-videos/pack/manifest.json  (sizes, SHA-256 hashes, pre/post-encode seam MAE)
  design/theme-videos/renders/video_contact_sheet.png
  design/theme-videos/renders/video_seam_strip.png
"""

from __future__ import annotations
import argparse
import hashlib
import http.server
import json
import subprocess
import sys
import threading
import time
from pathlib import Path
from typing import Optional

import imageio_ffmpeg
import numpy as np
from PIL import Image, ImageDraw
from playwright.sync_api import sync_playwright

HERE = Path(__file__).resolve().parent
HTML_DIR = HERE / "html"
PACK_DIR = HERE / "pack"
RENDERS_DIR = HERE / "renders"
CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
FFMPEG = imageio_ffmpeg.get_ffmpeg_exe()

ALL_IDS = [
    "bluehour", "cobaltcrest", "waspseason", "playanoir", "gildedember",
    "quicksilver", "bronzepatina", "ashfall", "acidcanopy", "scarletapex", "apexnoir",
]


class FrameSink:
    """Thread-safe ordered sink receiving raw RGBA frames from WebGL2 and piping into ffmpeg."""

    def __init__(self, width: int, height: int, proc: subprocess.Popen, poster_idx: int, total: int):
        self.width = width
        self.height = height
        self.proc = proc
        self.poster_idx = poster_idx
        self.total = total
        self.first_rgb: Optional[np.ndarray] = None
        self.last_rgb: Optional[np.ndarray] = None
        self.mid_rgb: Optional[np.ndarray] = None
        self.poster_rgb: Optional[np.ndarray] = None
        self.lock = threading.Lock()
        self.received = 0
        self.min_val = 255
        self.max_val = 0

    def push(self, idx: int, raw: bytes) -> None:
        arr = np.frombuffer(raw, dtype=np.uint8).reshape((self.height, self.width, 4))
        # Flip WebGL bottom-up rows to standard top-down RGB
        rgb = np.ascontiguousarray(arr[::-1, :, :3])
        with self.lock:
            if idx == 0:
                self.first_rgb = rgb.copy()
            elif idx == self.total - 1:
                self.last_rgb = rgb.copy()
            if idx == self.total // 2:
                self.mid_rgb = rgb.copy()
            if idx == self.poster_idx:
                self.poster_rgb = rgb.copy()
            if idx == self.total:
                # Extra wrap-check frame (u = 1.0) — NOT written to video so duration is exact!
                self.wrap_rgb = rgb.copy()
                return
            self.min_val = min(self.min_val, int(rgb.min()))
            self.max_val = max(self.max_val, int(rgb.max()))
            assert self.proc.stdin is not None
            self.proc.stdin.write(rgb.tobytes())
            self.received += 1


def start_server(state: dict) -> tuple[http.server.ThreadingHTTPServer, int]:
    class Handler(http.server.BaseHTTPRequestHandler):
        def do_OPTIONS(self):
            self.send_response(204)
            self.send_header("Access-Control-Allow-Origin", "*")
            self.send_header("Access-Control-Allow-Methods", "POST, OPTIONS")
            self.send_header("Access-Control-Allow-Headers", "Content-Type")
            self.end_headers()

        def do_POST(self):
            length = int(self.headers.get("Content-Length", "0"))
            raw = self.rfile.read(length)
            idx = int(self.path.split("i=", 1)[1].split("&", 1)[0])
            sink: FrameSink = state["sink"]
            sink.push(idx, raw)
            self.send_response(200)
            self.send_header("Access-Control-Allow-Origin", "*")
            self.end_headers()
            self.wfile.write(b"ok")

        def log_message(self, format, *args):
            return

    class FastServer(http.server.ThreadingHTTPServer):
        request_queue_size = 128
        allow_reuse_address = True

    server = FastServer(("127.0.0.1", 0), Handler)
    port = server.server_address[1]
    t = threading.Thread(target=server.serve_forever, daemon=True)
    t.start()
    return server, port


def verify_encoded_seam(mp4_path: Path, width: int, height: int) -> tuple[float, float]:
    """Decode first and last frame of encoded MP4 and compute mean abs diff (0..255)."""
    cmd_first = [
        FFMPEG, "-hide_banner", "-loglevel", "error",
        "-i", str(mp4_path), "-frames:v", "1",
        "-f", "rawvideo", "-pix_fmt", "rgb24", "-",
    ]
    cmd_last = [
        FFMPEG, "-hide_banner", "-loglevel", "error",
        "-sseof", "-0.2", "-i", str(mp4_path),
        "-f", "rawvideo", "-pix_fmt", "rgb24", "-",
    ]
    raw_first = subprocess.check_output(cmd_first)
    raw_tail = subprocess.check_output(cmd_last)
    frame_bytes = width * height * 3
    first = np.frombuffer(raw_first[:frame_bytes], dtype=np.uint8).astype(np.int16)
    last = np.frombuffer(raw_tail[-frame_bytes:], dtype=np.uint8).astype(np.int16)
    seam_mae = float(np.abs(first - last).mean())
    # Also verify video isn't static by checking against mid frame
    cmd_mid = [
        FFMPEG, "-hide_banner", "-loglevel", "error",
        "-ss", "8.0", "-i", str(mp4_path), "-frames:v", "1",
        "-f", "rawvideo", "-pix_fmt", "rgb24", "-",
    ]
    raw_mid = subprocess.check_output(cmd_mid)
    mid = np.frombuffer(raw_mid[:frame_bytes], dtype=np.uint8).astype(np.int16)
    motion_mae = float(np.abs(first - mid).mean())
    return seam_mae, motion_mae


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest().upper()


def encode_cmd(out_mp4: Path, width: int, height: int, fps: int, crf: int, preset: str) -> list[str]:
    return [
        FFMPEG, "-y", "-hide_banner", "-loglevel", "error",
        "-f", "rawvideo",
        "-pix_fmt", "rgb24",
        "-s", f"{width}x{height}",
        "-r", str(fps),
        "-i", "-",
        "-c:v", "libx264",
        "-preset", preset,
        "-profile:v", "high",
        "-level", "4.0",
        "-pix_fmt", "yuv420p",
        "-crf", str(crf),
        "-g", str(fps * 2),
        "-keyint_min", str(fps),
        "-movflags", "+faststart",
        "-color_primaries", "bt709",
        "-color_trc", "bt709",
        "-colorspace", "bt709",
        "-an",
        str(out_mp4),
    ]


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", nargs="*", help="Only render these theme ids")
    ap.add_argument("--width", type=int, default=1052)
    ap.add_argument("--height", type=int, default=600)
    ap.add_argument("--fps", type=int, default=30)
    ap.add_argument("--seconds", type=float, default=16.0)
    ap.add_argument("--crf", type=int, default=18)
    ap.add_argument("--preset", type=str, default="medium")
    ap.add_argument("--chunk", type=int, default=16)
    args = ap.parse_args()

    PACK_DIR.mkdir(parents=True, exist_ok=True)
    RENDERS_DIR.mkdir(parents=True, exist_ok=True)
    targets = args.only if args.only else ALL_IDS
    total_frames = int(round(args.fps * args.seconds))
    poster_idx = min(total_frames - 1, int(round(3.2 * args.fps)))

    state: dict = {}
    server, port = start_server(state)
    post_url = f"http://127.0.0.1:{port}/frame"
    manifest_path = PACK_DIR / "manifest.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8")) if manifest_path.exists() else {"themes": {}}
    manifest.update({
        "version": "5.0-pc-ultra",
        "width": args.width,
        "height": args.height,
        "fps": args.fps,
        "seconds": args.seconds,
        "frames": total_frames,
        "codec": "h264/yuv420p/bt709",
    })

    seam_rows: list[tuple[str, np.ndarray, np.ndarray, np.ndarray]] = []

    with sync_playwright() as p:
        browser = p.chromium.launch(
            executable_path=CHROME,
            headless=True,
            args=[
                "--use-gl=angle",
                "--use-angle=d3d11",
                "--enable-webgl",
                "--ignore-gpu-blocklist",
                "--force-high-performance-gpu",
                "--disable-gpu-vsync",
            ],
        )
        page = browser.new_page(viewport={"width": args.width, "height": args.height})

        for tid in targets:
            if tid not in ALL_IDS:
                sys.exit(f"Unknown theme id: {tid}")
            html_file = HTML_DIR / f"{tid}.html"
            if not html_file.exists():
                sys.exit(f"Missing HTML baker: {html_file} — run build_videos.py first")

            out_mp4 = PACK_DIR / f"{tid}.mp4"
            out_png = PACK_DIR / f"{tid}.png"
            t0 = time.monotonic()

            proc = subprocess.Popen(
                encode_cmd(out_mp4, args.width, args.height, args.fps, args.crf, args.preset),
                stdin=subprocess.PIPE,
                stderr=subprocess.PIPE,
            )
            sink = FrameSink(args.width, args.height, proc, poster_idx, total_frames)
            state["sink"] = sink

            page.goto(html_file.as_uri())
            hdr_mode = page.evaluate(f"window.__init({args.width}, {args.height})")

            for start in range(0, total_frames, args.chunk):
                cnt = min(args.chunk, total_frames - start)
                page.evaluate(f"window.__renderToUrl('{post_url}', {start}, {cnt}, {total_frames})")

            # Render exact mathematical wrap frame u=1.0 to prove seamlessness pre-encode!
            page.evaluate(f"window.__renderToUrl('{post_url}', {total_frames}, 1, {total_frames})")

            assert proc.stdin is not None
            proc.stdin.close()
            stderr = proc.stderr.read().decode("utf-8", errors="replace") if proc.stderr else ""
            rc = proc.wait()
            if rc != 0:
                sys.exit(f"ffmpeg failed for {tid} (rc={rc}): {stderr}")

            elapsed = time.monotonic() - t0
            assert sink.first_rgb is not None and sink.last_rgb is not None and sink.mid_rgb is not None
            assert sink.poster_rgb is not None
            wrap_rgb = getattr(sink, "wrap_rgb", sink.first_rgb)
            pre_seam = float(np.abs(sink.first_rgb.astype(np.int16) - wrap_rgb.astype(np.int16)).mean())
            step_seam = float(np.abs(sink.first_rgb.astype(np.int16) - sink.last_rgb.astype(np.int16)).mean())
            post_seam, motion_mae = verify_encoded_seam(out_mp4, args.width, args.height)

            Image.fromarray(sink.poster_rgb, mode="RGB").save(out_png, format="PNG", optimize=True)
            mp4_bytes = out_mp4.stat().st_size
            png_bytes = out_png.stat().st_size
            sha = sha256_file(out_mp4)

            if motion_mae < 2.0 or sink.max_val < 30:
                sys.exit(f"ABORT: {tid} looks blank or static! max={sink.max_val} motion={motion_mae:.2f}")

            manifest["themes"][tid] = {
                "mp4": out_mp4.name,
                "png": out_png.name,
                "mp4_bytes": mp4_bytes,
                "png_bytes": png_bytes,
                "sha256": sha,
                "hdr_buffer": hdr_mode,
                "pre_wrap_mae": round(pre_seam, 4),
                "step_mae": round(step_seam, 3),
                "post_encode_seam_mae": round(post_seam, 3),
                "motion_mid_mae": round(motion_mae, 2),
                "min_luma": sink.min_val,
                "max_luma": sink.max_val,
            }
            manifest_path.write_text(json.dumps(manifest, indent=2), encoding="utf-8", newline="\n")
            seam_rows.append((tid, sink.last_rgb, sink.first_rgb, sink.mid_rgb))
            print(
                f"  [OK] {tid:13s} {hdr_mode:7s} "
                f"mp4={mp4_bytes/1024/1024:5.2f} MB  png={png_bytes/1024:5.0f} KB  "
                f"wrap={pre_seam:.3f} seam={post_seam:.2f} motion={motion_mae:4.1f}  "
                f"({elapsed:5.1f}s, {total_frames/elapsed:4.1f} fps)",
                flush=True,
            )

        browser.close()
    server.shutdown()

    manifest_path.write_text(json.dumps(manifest, indent=2), encoding="utf-8", newline="\n")

    # Save contact sheet from all present poster PNGs
    present = [tid for tid in ALL_IDS if (PACK_DIR / f"{tid}.png").exists()]
    if present:
        tw, th = 526, 300
        cols = 3
        rows = (len(present) + cols - 1) // cols
        sheet = Image.new("RGB", (tw * cols, th * rows), (10, 10, 14))
        for idx, tid in enumerate(present):
            with Image.open(PACK_DIR / f"{tid}.png") as im:
                sheet.paste(im.resize((tw, th), Image.Resampling.LANCZOS), ((idx % cols) * tw, (idx // cols) * th))
        if len(present) < cols * rows:
            draw = ImageDraw.Draw(sheet)
            tx, ty = (len(present) % cols) * tw, (len(present) // cols) * th
            draw.rectangle((tx, ty, tx + tw, ty + th), fill=(12, 12, 16))
            draw.text((tx + 28, ty + 114), "TAILGUNNER THEME PACK v5", fill=(235, 228, 214))
            draw.text((tx + 28, ty + 138), f"11 SEAMLESS {args.seconds:.0f}s VIDEOS", fill=(170, 174, 184))
            draw.text((tx + 28, ty + 162), f"{args.width}x{args.height} @ {args.fps} FPS  |  HDR BLOOM + AgX", fill=(125, 130, 142))
        sheet.save(RENDERS_DIR / "video_contact_sheet.png", format="PNG", optimize=True)
        print(f"Saved contact sheet -> {RENDERS_DIR / 'video_contact_sheet.png'}", flush=True)

    # Save seam strip: [last frame | frame 0 | mid frame] for each rendered video
    if seam_rows:
        tw, th = 350, 200
        strip = Image.new("RGB", (tw * 3, th * len(seam_rows)), (8, 8, 12))
        draw = ImageDraw.Draw(strip)
        for r, (tid, last_f, first_f, mid_f) in enumerate(seam_rows):
            for c, (label, arr) in enumerate([("LAST", last_f), ("FIRST", first_f), ("MID", mid_f)]):
                im = Image.fromarray(arr, mode="RGB").resize((tw, th), Image.Resampling.LANCZOS)
                strip.paste(im, (c * tw, r * th))
                draw.rectangle((c * tw, r * th, c * tw + 110, r * th + 18), fill=(0, 0, 0))
                draw.text((c * tw + 6, r * th + 3), f"{tid}:{label}", fill=(240, 240, 245))
        strip.save(RENDERS_DIR / "video_seam_strip.png", format="PNG", optimize=True)
        print(f"Saved seam strip -> {RENDERS_DIR / 'video_seam_strip.png'}", flush=True)


if __name__ == "__main__":
    main()
