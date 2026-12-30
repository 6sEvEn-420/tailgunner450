package com.tailgunner450.app

/**
 * Geometry of the home-screen media card inside the 526x300 stream, shared by [DashRenderer] and
 * the unit tests. Stream coordinates, not pixels on the phone: the preview scales them with the
 * frame. The card is widened from the old 238 to 258 so the 54 px album-art tile fits on the left
 * while the text column still gets at least the old 158 px budget (it gets 164).
 */
internal object MediaCardLayout {
    const val CARD_X = 44f
    const val CARD_Y = 142f
    const val CARD_W = 258f
    const val CARD_H = 78f
    const val CARD_RADIUS = 18f

    // Album-art tile on the left of the card (also the no-art placeholder tile).
    const val ART_INSET_X = 12f
    const val ART_INSET_Y = 12f
    const val ART_SIZE = 54f
    const val ART_RADIUS = 10f
    const val ART_X = CARD_X + ART_INSET_X
    const val ART_Y = CARD_Y + ART_INSET_Y
    const val ART_RIGHT = ART_X + ART_SIZE
    const val ART_BOTTOM = ART_Y + ART_SIZE

    /** Edge of the pre-scaled, pre-rounded square album-art bitmap the renderer draws. */
    const val ART_SCALE = 128
    const val ART_CORNER_PX = ART_SCALE * (ART_RADIUS / ART_SIZE)

    // Text column: starts a 12 px gutter right of the art, 16 px clear of the card's right side.
    const val TEXT_GUTTER = 12f
    const val TEXT_X = ART_RIGHT + TEXT_GUTTER
    const val TEXT_RIGHT_PAD = 16f
    const val TEXT_MAX_W = CARD_X + CARD_W - TEXT_RIGHT_PAD - TEXT_X
    const val TITLE_BASELINE = CARD_Y + 34f
    const val SUB_BASELINE = CARD_Y + 55f
    const val UNDERLINE_TOP = CARD_Y + 64f
    const val UNDERLINE_BOTTOM = CARD_Y + 67f
    const val UNDERLINE_W = 34f

    // Equaliser shown in the placeholder tile when the playing app shares no artwork.
    const val EQ_BARS = 5
    const val EQ_BAR_W = 3.5f
    const val EQ_BAR_STEP = 6f
    const val EQ_BAR_MAX_H = 22f
    const val EQ_CX = ART_X + ART_SIZE / 2f
    const val EQ_GROUP_W = (EQ_BARS - 1) * EQ_BAR_STEP + EQ_BAR_W
    const val EQ_BASE_Y = ART_Y + ART_SIZE / 2f + EQ_BAR_MAX_H / 2f
    const val EQ_TOP_MIN = EQ_BASE_Y - EQ_BAR_MAX_H
}
