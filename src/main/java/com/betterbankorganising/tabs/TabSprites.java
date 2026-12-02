/*
 * Copyright (c) 2018, Tomas Slusny <slusnucky@gmail.com>
 * Copyright (c) 2018, Ron Young <https://github.com/raiyni>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.betterbankorganising.tabs;

import lombok.Getter;
import net.runelite.client.game.SpriteOverride;

public enum TabSprites implements SpriteOverride
{
	TAB_BACKGROUND(-160068, "tag-tab.png"),
	TAB_BACKGROUND_ACTIVE(-160069, "tag-tab-active.png"),
	UP_ARROW(-160070, "up-arrow.png"),
	DOWN_ARROW(-160071, "down-arrow.png"),
	NEW_TAB(-160067, "bank-chest-menu.png"),
    FOLDER_OPEN(-160061, "folder-open.png"),
    FOLDER_CLOSED(-160062, "folder-closed.png"),
    CAMERA(-160063, "camera.png"),
    CAMERA_HOVER(-160064, "camera-hover.png"),
    POTION_SOURCE_OPEN(-160065, "potion-source-open.png"),
    POTION_SOURCE_CLOSED(-160066, "potion-source-closed.png"),
    TITLE_BUTTON(-160060, "title-button.png"),
    TITLE_BUTTON_HOVER(-160059, "title-button-hover.png"),
    UNDO_ARROW(-160058, "undo-arrow.png"),
    REDO_ARROW(-160057, "redo-arrow.png");

	@Getter
	private int spriteId;

    private final int preferredSpriteId;

	@Getter
	private final String fileName;

    TabSprites(int preferredSpriteId, String fileName)
    {
        this.preferredSpriteId = preferredSpriteId;
        this.spriteId = preferredSpriteId;
        this.fileName = fileName;
    }

    int preferredSpriteId() { return preferredSpriteId; }
    void useSpriteId(int spriteId) { this.spriteId = spriteId; }
}
