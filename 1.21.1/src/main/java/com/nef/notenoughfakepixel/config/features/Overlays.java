package com.nef.notenoughfakepixel.config.features;

import com.google.gson.annotations.Expose;
import com.nef.notenoughfakepixel.config.position.Position;
import com.nef.notenoughfakepixel.features.skyblock.overlays.stats.PlayerStatBars;
import io.github.notenoughupdates.moulconfig.annotations.*;

public class Overlays {
    private static final Position DEFAULT_HEALTH = new Position(-55, -94, true, false);
    private static final Position DEFAULT_MANA = new Position(55, -94, true, false);
    private static final Position DEFAULT_XP = new Position(0, -108, true, false);
    private static final Position DEFAULT_SPEED = new Position(-55, -80, true, false);
    private static final Position DEFAULT_DEFENSE = new Position(55, -80, true, false);

    @Expose
    @ConfigOption(name = "Equipment Overlay", desc = "Show your equipped necklace, cloak, belt, and gloves or bracelet beside the inventory.")
    @ConfigEditorBoolean
    public boolean equipment = true;

    @Expose
    @Category(name = "Stat Bars", desc = "Setting for Stat Bars")
    public StatBars statBars = new StatBars();

    public static class StatBars {

            @Expose
            @ConfigOption(name = "Enable Stat Bars", desc = "Enable/Disable this feature")
            @ConfigEditorBoolean
            public boolean statOverlay = false;

            @Expose
            @ConfigOption(name = "Hide Action Bar Stats", desc = "Hide the default health, mana, and defense text while keeping other action bar messages")
            @ConfigEditorBoolean
            public boolean disableActionBar = false;

            @Expose
            @ConfigOption(name = "Hide Vanilla Bars", desc = "Hide vanilla hearts, armor, hunger, mount health, and XP when live stats are available")
            @ConfigEditorBoolean
            public boolean disableIcons = false;

            @ConfigOption(name = "Stat Bar Positions", desc = "Move the health, mana, XP, speed, and defense bars")
            @ConfigEditorButton(buttonText = "Edit Positions")
            public transient Runnable editPositions = PlayerStatBars::editPositions;
    }

    @Expose
    @Category(name = "Health Bar", desc = "Settings for the health bar")
    public HealthBarSettings healthBarSettings = new HealthBarSettings();

    @Expose
    @Category(name = "Mana Bar", desc = "Settings for the mana bar")
    public ManaBarSettings manaBarSettings = new ManaBarSettings();

    @Expose
    @Category(name = "XP Bar", desc = "Settings for the XP bar")
    public ExpBarSettings expBarSettings = new ExpBarSettings();

    @Expose
    @Category(name = "Speed Bar", desc = "Settings for the speed bar")
    public SpeedBarSettings speedBarSettings = new SpeedBarSettings();

    @Expose
    @Category(name = "Defense Bar", desc = "Settings for the defense bar")
    public DefenceBarSettings defenceBarSettings = new DefenceBarSettings();

    public static class HealthBarSettings {

            @Expose
            @ConfigOption(name = "Health Bar", desc = "Enable/Disable health bar")
            @ConfigEditorBoolean
            public boolean healthBar = true;

            @Expose
            @ConfigOption(name = "Bar Length", desc = "How long the health bar is")
            @ConfigEditorDropdown(values = {"Tiny","Small","Medium","Large"})
            public int barLengthH = 2;

            @Expose
            @ConfigOption(name = "Bar Color", desc = "Color of the filled part of the health bar.")
            @ConfigEditorColour
            public String barColor = "0:255:255:184:191";

            @Expose
            public Position posHealth = DEFAULT_HEALTH;
    }

    public static class ManaBarSettings {

            @Expose
            @ConfigOption(name = "Mana Bar", desc = "Enable/Disable mana bar")
            @ConfigEditorBoolean
            public boolean manaBar = true;

            @Expose
            @ConfigOption(name = "Bar Length", desc = "How long the mana bar is")
            @ConfigEditorDropdown(values = {"Tiny","Small","Medium","Large"})
            public int barLengthM = 2;

            @Expose
            @ConfigOption(name = "Bar Color", desc = "Color of the filled part of the mana bar.")
            @ConfigEditorColour
            public String barColor = "0:255:173:234:255";

            @Expose
            public Position posMana = DEFAULT_MANA;
    }

    public static class ExpBarSettings {

            @Expose
            @ConfigOption(name = "XP Bar", desc = "Enable the experience bar")
            @ConfigEditorBoolean
            public boolean expBar = true;

            @Expose
            @ConfigOption(name = "Bar Length", desc = "How long the exp bar is")
            @ConfigEditorDropdown(values = {"Tiny","Small","Medium","Large"})
            public int barLengthE = 3;

            @Expose
            @ConfigOption(name = "Bar Color", desc = "Color of the filled part of the XP bar.")
            @ConfigEditorColour
            public String barColor = "0:255:201:241:181";

            @Expose
            public Position posExp = DEFAULT_XP;
    }

    public static class SpeedBarSettings {

            @Expose
            @ConfigOption(name = "Speed Bar", desc = "Enable/Disable speed bar")
            @ConfigEditorBoolean
            public boolean speedBar = true;

            @Expose
            @ConfigOption(name = "Bar Length", desc = "How long the speed bar is")
            @ConfigEditorDropdown(values = {"Tiny","Small","Medium","Large"})
            public int barLengthS = 2;

            @Expose
            @ConfigOption(name = "Bar Color", desc = "Color of the filled part of the speed bar.")
            @ConfigEditorColour
            public String barColor = "0:255:239:243:247";

            @Expose
            public Position posSpeed = DEFAULT_SPEED;
    }

    public static class DefenceBarSettings {

            @Expose
            @ConfigOption(name = "Defense Bar", desc = "Enable the defense bar")
            @ConfigEditorBoolean
            public boolean defenceBar = true;

            @Expose
            @ConfigOption(name = "Bar Length", desc = "How long the defence bar is")
            @ConfigEditorDropdown(values = {"Tiny","Small","Medium","Large"})
            public int barLengthD = 2;

            @Expose
            @ConfigOption(name = "Bar Color", desc = "Color of the filled part of the defense bar.")
            @ConfigEditorColour
            public String barColor = "0:255:222:208:255";

            @Expose
            public Position posDefense = DEFAULT_DEFENSE;
    }

    public boolean migrateStatBarPositions() {
        if (!new Position(100, 100).equals(healthBarSettings.posHealth)
                || !new Position(200, 100).equals(manaBarSettings.posMana)
                || !new Position(200, 200).equals(expBarSettings.posExp)
                || !new Position(300, 100).equals(speedBarSettings.posSpeed)
                || !new Position(300, 200).equals(defenceBarSettings.posDefense)) return false;

        healthBarSettings.posHealth = DEFAULT_HEALTH;
        manaBarSettings.posMana = DEFAULT_MANA;
        expBarSettings.posExp = DEFAULT_XP;
        speedBarSettings.posSpeed = DEFAULT_SPEED;
        defenceBarSettings.posDefense = DEFAULT_DEFENSE;
        return true;
    }
}

