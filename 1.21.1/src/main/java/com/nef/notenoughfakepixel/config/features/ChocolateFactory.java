package com.nef.notenoughfakepixel.config.features;

import com.google.gson.annotations.Expose;
import com.nef.notenoughfakepixel.config.position.Position;
import com.nef.notenoughfakepixel.features.skyblock.chocolate.ChocolateEggTimer;
import io.github.notenoughupdates.moulconfig.annotations.*;

public class ChocolateFactory {

    @Expose
    @ConfigOption(name = "Show Waypoints on Chocolate Eggs", desc = "Show waypoints on chocolate eggs")
    @ConfigEditorBoolean
    public boolean chocolateChocolateEggWaypoints = true;

    @Expose
    @ConfigOption(name = "Show best upgrade on Chocolate factory", desc = "Show the best upgrade available")
    @ConfigEditorBoolean
    public boolean chocolateChocolateShowBestUpgrade = true;

    @Expose
    @ConfigOption(name = "Chocolate Eggs Waypoints Color", desc = "Color of chocolate eggs waypoints")
    @ConfigEditorColour
    public String chocolateChocolateEggWaypointsColor = "0:210:105:30:255";

    @Expose
    @ConfigOption(name = "Chocolate Egg Timer", desc = "Show a timer for the next chocolate egg spawn")
    @ConfigEditorBoolean
    public boolean chocolateEggTimer = false;

    @Expose
    @ConfigOption(name = "Notify on new Egg Hunt day", desc = "Notifies in the screen when new egg hunt day starts")
    @ConfigEditorBoolean
    public boolean huntDayNotifier = false;

    @Expose
    @ConfigOption(name = "Notify on New Egg", desc = "Show a title and play a sound when a chocolate egg spawns.")
    @ConfigEditorBoolean
    public boolean eggSpawnNotifier = false;

    @Expose
    @ConfigOption(name = "Scale", desc = "Scale of the Egg Timer")
    @ConfigEditorSlider(minValue = 0.5f, maxValue = 5.0f, minStep = 0.1f)
    public float eggTimerScale = 1.0f;

    @ConfigOption(name = "Edit Position", desc = "Move the Chocolate Egg Timer on the HUD")
    @ConfigEditorButton(buttonText = "Edit")
    public transient Runnable editEggTimerPos = () ->
            ChocolateEggTimer.editPosition(this.eggTimerPos, this.eggTimerScale, position -> this.eggTimerPos = position);

    @Expose
    public Position eggTimerPos = new Position(0, 0, true, true);

}

