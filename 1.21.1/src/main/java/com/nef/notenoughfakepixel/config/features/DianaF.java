package com.nef.notenoughfakepixel.config.features;

import com.google.gson.annotations.Expose;
import com.nef.notenoughfakepixel.config.position.Position;
import com.nef.notenoughfakepixel.features.skyblock.diana.DianaBurrows;
import io.github.notenoughupdates.moulconfig.annotations.*;
import org.lwjgl.glfw.GLFW;

public class DianaF {

    @Expose
    @ConfigOption(name = "Minos Inquisitor Alert", desc = "Announce your own Inquisitor digs in party chat and mark party reports in the same Hub")
    @ConfigEditorBoolean
    public boolean dianaMinosInquisitorAlert = true;

    @Expose
    @ConfigOption(name = "Minos Inquisitor Outline", desc = "Highlight Minos Inquisitors with a colored glow")
    @ConfigEditorBoolean
    public boolean dianaMinosInquisitorOutline = true;

    @Expose
    @ConfigOption(name = "Inq outline Color", desc = "Color of the inquisitor outline")
    @ConfigEditorColour
    public String dianaInqOutlineColor = "0:100:0:255:255";

    @Expose
    @ConfigOption(name = "Diana Waypoint Sounds", desc = "Play a sound when a burrow is first detected")
    @ConfigEditorBoolean
    public boolean dianaWaypointSounds = true;

    @Expose
    @ConfigOption(name = "Mute Diana Explosion Sounds", desc = "Mute the explosion sound used when digging up a burrow")
    @ConfigEditorBoolean
    public boolean dianaDisableDianaExplosionSounds = false;

    @Expose
    @ConfigOption(name = "Hide Ancestral Spade Cooldown Messages", desc = "Hide cooldown messages after using the Ancestral Spade")
    @ConfigEditorBoolean
    public boolean dianaCancelCooldownSpadeMessage = true;

    @Expose
    @Category(name = "Burrow Settings", desc = "Settings for burrow waypoints and visuals")
    public BurrowSettings burrowSettings = new BurrowSettings();

    @Expose
    @Category(name = "Mob Settings", desc = "Settings for Gaia Construct and Siamese")
    public MobSettings mobSettings = new MobSettings();

    public static class BurrowSettings {

            @Expose
            @ConfigOption(name = "Show Burrow Guess", desc = "Show a guess to the burrow")
            @ConfigEditorBoolean
            public boolean dianaBurrowGuess = true;

            @Expose
            @ConfigOption(name = "Burrow Guess Tracer", desc = "Draw a line from the crosshair to the estimated burrow")
            @ConfigEditorBoolean
            public boolean dianaTracerBurrowGuess = true;

            @Expose
            @ConfigOption(name = "Burrow Guess Tracer Color", desc = "Color of burrow guess tracer")
            @ConfigEditorColour
            public String dianaGuessBurrowTracerColor = "0:100:0:255:255";

            @Expose
            @ConfigOption(name = "Warp Helper", desc = "Show the closest enabled warp when it gets you nearer to the estimated burrow")
            @ConfigEditorBoolean
            public boolean dianaWarpHelper = true;

            @Expose
            @ConfigOption(name = "Warp Keybind", desc = "Keybind to quickly warp to the nearest guess burrow")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_H)
            public int warpKeybind = GLFW.GLFW_KEY_H;

            @Expose
            @ConfigOption(name = "Warp Helper Scale", desc = "Scale of the warp text")
            @ConfigEditorSlider(minValue = 1.0f, maxValue = 5.0f, minStep = 0.1f)
            public float warpHelperScale = 1.0f;

            @Expose
            @ConfigOption(name = "Dark Auction warp", desc = "")
            @ConfigEditorBoolean
            public boolean dianaWarpDa = true;

            @Expose
            @ConfigOption(name = "Museum warp", desc = "")
            @ConfigEditorBoolean
            public boolean dianaWarpMuseum = true;

            @Expose
            @ConfigOption(name = "Crypts warp", desc = "")
            @ConfigEditorBoolean
            public boolean dianaWarpCrypts = true;

            @Expose
            @ConfigOption(name = "Castle warp", desc = "")
            @ConfigEditorBoolean
            public boolean dianaWarpCastle = true;

            @Expose
            @ConfigOption(name = "Show Waypoints on Burrows", desc = "Show waypoints on burrows")
            @ConfigEditorBoolean
            public boolean dianaShowWaypointsBurrows = true;

            @Expose
            @ConfigOption(name = "Empty Burrow Color", desc = "Color of empty burrows")
            @ConfigEditorColour
            public String dianaEmptyBurrowColor = "0:100:0:255:255";

            @Expose
            @ConfigOption(name = "Burrow Waypoint Labels", desc = "Show labels on burrows and Inquisitor waypoints")
            @ConfigEditorBoolean
            public boolean dianaShowLabelsWaypoints = true;

            @Expose
            @ConfigOption(name = "Mob Burrow Color", desc = "Color of mob burrows")
            @ConfigEditorColour
            public String dianaMobBurrowColor = "0:255:255:255:255";

            @Expose
            @ConfigOption(name = "Burrow Waypoint Tracers", desc = "Draw lines from the crosshair to burrows and Inquisitor waypoints")
            @ConfigEditorBoolean
            public boolean dianaShowTracersWaypoints = true;

            @Expose
            @ConfigOption(name = "Treasure Burrow Color", desc = "Color of treasure burrows")
            @ConfigEditorColour
            public String dianaTreasureBurrowColor = "0:255:0:0:255";

            @Expose
            public Position warpHelperPos = new Position(10, 10, false, true);

            @ConfigOption(name = "Edit Warp Helper Position", desc = "Move the Diana warp prompt on the HUD")
            @ConfigEditorButton(buttonText = "Edit")
            public transient Runnable editWarpHelperPosition = () -> DianaBurrows.editWarpPosition(warpHelperPos,
                    warpHelperScale, position -> warpHelperPos = position);
    }

    public static class MobSettings {

            @Expose
            @ConfigOption(name = "Track Gaia Hits", desc = "Track when Gaia Construct can be damaged")
            @ConfigEditorBoolean
            public boolean dianaGaiaConstruct = true;

            @Expose
            @ConfigOption(name = "Gaia Hittable Color", desc = "Color when Gaia is hittable")
            @ConfigEditorColour
            public String dianaGaiaHittableColor = "0:250:255:0:255";

            @Expose
            @ConfigOption(name = "Show Hittable Siamese", desc = "Show when Siamese can be damaged")
            @ConfigEditorBoolean
            public boolean dianaSiamese = true;

            @Expose
            @ConfigOption(name = "Gaia Un-hittable Color", desc = "Color when Gaia is not hittable")
            @ConfigEditorColour
            public String dianaGaiaUnhittableColor = "0:255:0:0:255";

            @Expose
            @ConfigOption(name = "Siamese Hittable Color", desc = "Color when Siamese is hittable")
            @ConfigEditorColour
            public String dianaSiameseHittableColor = "0:250:255:0:255";
    }

}
