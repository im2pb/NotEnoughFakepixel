package com.nef.notenoughfakepixel.config.features;

import com.google.gson.annotations.Expose;
import com.nef.notenoughfakepixel.features.skyblock.qol.abiphone.AbiphonePanel;
import com.google.gson.annotations.SerializedName;
import com.nef.notenoughfakepixel.alerts.Alerts;
import com.nef.notenoughfakepixel.config.position.Position;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.RelicWaypoints;
import com.nef.notenoughfakepixel.features.skyblock.qol.DarkAhTimer;
import com.nef.notenoughfakepixel.features.skyblock.qol.customaliases.CustomAliases;
import io.github.notenoughupdates.moulconfig.annotations.*;
import org.lwjgl.glfw.GLFW;

public class QualityOfLife {
    @Expose
    @ConfigOption(name = "Hide Players", desc = "Hide other players while keeping NPCs and player-shaped mobs visible")
    @ConfigEditorBoolean
    public boolean qolHidePlayers = false;

    @Expose
    @ConfigOption(name = "Abiphone Panel", desc = "Enable the Abiphone contact panel")
    @ConfigEditorBoolean
    public boolean qolAbiphone = true;

    @Expose
    @ConfigOption(name = "Open Abiphone Panel", desc = "Key that opens the Abiphone contact panel")
    @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_UNKNOWN)
    public int qolAbiphoneKey = GLFW.GLFW_KEY_UNKNOWN;

    @Expose
    public String qolAbiphoneContacts = AbiphonePanel.DEFAULT_CONTACTS;

    @ConfigOption(name = "Abiphone Contacts", desc = "Edit the Abiphone contact list")
    @ConfigEditorButton(buttonText = "Edit")
    public transient Runnable editAbiphoneContacts = AbiphonePanel::editContacts;

    @ConfigOption(name = "NEF Alerts", desc = "Create custom alerts for matching chat messages.")
    @ConfigEditorButton(buttonText = "Edit")
    public transient Runnable nefAlerts = Alerts::open;

    @ConfigOption(name = "NEF Aliases", desc = "Create short commands and optional keybinds")
    @ConfigEditorButton(buttonText = "Edit")
    public transient Runnable nefAlias = CustomAliases::open;

    @Expose
    //@ConfigOption(name = "NEF Capes", desc = "Choose from a variety of capes provided by nef")
    //@ConfigEditorButton(runnableId = "nefCapes", buttonText = "Choose")
    public String nefCapes = "";

    @Expose
    @ConfigOption(name = "1.12 Crop Height", desc = "Use 1.12 targeting heights for wheat, carrots, potatoes, and nether wart")
    @ConfigEditorBoolean
    public boolean qolCropsHeight = false;

    @Expose
    @ConfigOption(name = "Disable Block Breaking Particles", desc = "Disable block breaking particles")
    @ConfigEditorBoolean
    public boolean qolHideBlockBreakingParticles = false;

    @Expose
    @ConfigOption(name = "Disable Potion Effects in Inventory", desc = "Hide the active potion effects panel in the inventory.")
    @ConfigEditorBoolean
    public boolean qolDisablePotionEffects = true;

    @Expose
    @ConfigOption(name = "Disable Potion Effects in HUD", desc = "Hide the potion effect icons in the top-right corner of the SkyBlock HUD.")
    @ConfigEditorBoolean
    public boolean qolDisablePotionEffectsHud = true;

    @Expose
    @ConfigOption(name = "Middle Click on Menus", desc = "Send middle clicks when left-clicking supported SkyBlock menus")
    @ConfigEditorBoolean
    public boolean qolMiddleClickChests = false;

    @Expose
    @ConfigOption(name = "Visual Cooldowns", desc = "Show item icons and countdowns on the HUD when the server reports a cooldown.")
    @ConfigEditorBoolean
    public boolean qolVisualCooldowns = true;

    @Expose
    @ConfigOption(name = "Disable Enderman Teleport", desc = "Skip the teleport trail and snap Endermen to their destination in SkyBlock")
    @ConfigEditorBoolean
    public boolean qolDisableEnderManTeleport = true;

    @Expose
    @ConfigOption(name = "Full Block Lever", desc = "Extend the lever hitbox across its mounting face")
    @ConfigEditorBoolean
    public boolean qolFullBlockLever = true;

    @Expose
    @ConfigOption(name = "Full Block Button", desc = "Extend the button hitbox across its mounting face")
    @ConfigEditorBoolean
    public boolean qolFullBlockButton = true;

    @Expose
    @ConfigOption(name = "Block Placing Items", desc = "Prevent items from being placed as blocks")
    @ConfigEditorBoolean
    public boolean qolBlockPlacingItems = true;

    @Expose
    @ConfigOption(name = "Show Unclaimed Contests", desc = "Show unclaimed Jacob rewards")
    @ConfigEditorBoolean
    public boolean qolShowJacobRewards = true;

    @Expose
    @ConfigOption(name = "Show Active Wardrobe slot", desc = "Show active wardrobe slot")
    @ConfigEditorBoolean
    public boolean qolShowWardrobeSlot = true;

    @Expose
    @ConfigOption(name = "Disable Watchdog & Info Messages", desc = "Disable watchdog and info messages")
    @ConfigEditorBoolean
    public boolean qolDisableWatchdogInfo = true;

    @Expose
    @ConfigOption(name = "Disable Friend Join/Left Messages", desc = "Disable friend join/left messages")
    @ConfigEditorBoolean
    public boolean qolDisableFriendJoin = false;

    @Expose
    @ConfigOption(name = "Disable Zombie Rare Drops Messages", desc = "Disable zombie rare drops messages")
    @ConfigEditorBoolean
    public boolean qolDisableZombieRareDrops = true;

    @Expose
    @ConfigOption(name = "Disable 'Selling Ranks' Messages", desc = "Disable 'selling ranks' messages")
    @ConfigEditorBoolean
    public boolean qolDisableSellingRanks = false;

    @Expose
    @ConfigOption(name = "Disable Server Announcements", desc = "Disable Fakepixel announcement/promo spam messages (help, store, discord, report, social media, etc.)")
    @ConfigEditorBoolean
    public boolean qolDisableServerAnnouncements = true;

    @Expose
    @ConfigOption(name = "Disable Game Invite Spam", desc = "Disable server-wide game invitation messages (e.g. 'invites you to play BedWars Solo')")
    @ConfigEditorBoolean
    public boolean qolDisableGameInvites = true;

    @Expose
    @ConfigOption(name = "No Hurt Camera", desc = "Disable hurt camera effect")
    @ConfigEditorBoolean
    public boolean qolNoHurtCam = true;

    @Expose
    @ConfigOption(name = "Hide Flaming Fists", desc = "Hide flaming fists")
    @ConfigEditorBoolean
    public boolean qolHideFlamingFists = false;

    @Expose
    @ConfigOption(name = "Hide Dead Mobs", desc = "Hide dead mobs")
    @ConfigEditorBoolean
    public boolean qolHideDyingMobs = true;

    @Expose
    @ConfigOption(name = "Show Relic Waypoints", desc = "Mark uncollected relics in Spider’s Den")
    @ConfigEditorBoolean
    public boolean qolRelicWaypoints = false;

    @ConfigOption(name = "Reset Relic Progress", desc = "Clear locally recorded relics for the active SkyBlock profile")
    @ConfigEditorButton(buttonText = "Reset")
    public transient Runnable resetRelicProgress = RelicWaypoints::confirmReset;

    @Expose
    @ConfigOption(name = "Reforge Helper", desc = "Show the current Blacksmith reforge and stop rerolls when it matches your target")
    @ConfigEditorBoolean
    public boolean qolReforgeHelper = true;

    @Expose
    @ConfigOption(name = "Enable Smooth AOTE", desc = "Smooth first-person camera movement when teleporting with AOTE or AOTV")
    @ConfigEditorBoolean
    public boolean enableSmoothAote = false;

    @Expose
    @Category(name = "Visual Tweaks", desc = "Settings for visual enhancements")
    public VisualTweaks visualTweaks = new VisualTweaks();

    @Expose
    @Category(name = "Pingless Cactus", desc = "Client-side cactus breaking prediction for Cactus Knives")
    public PinglessCactusSettings pinglessCactus = new PinglessCactusSettings();

    @Expose
    @Category(name = "Etherwarp Settings", desc = "Settings for etherwarp features")
    public EtherwarpSettings etherwarpSettings = new EtherwarpSettings();

    @Expose
    @Category(name = "Shortcuts", desc = "Settings for shortcut keybinds")
    public Shortcuts shortcuts = new Shortcuts();

    @Expose
    @Category(name = "Sound Tweaks", desc = "Settings for sound modifications")
    public SoundTweaks soundTweaks = new SoundTweaks();

    @Expose
    @Category(name = "Item Animation", desc = "Settings for item animation adjustments")
    public ItemAnimation itemAnimation = new ItemAnimation();

    @Expose
    @Category(name = "Item Salvaging", desc = "Settings for item salvaging")
    public ItemSalvaging itemSalvaging = new ItemSalvaging();

    @Expose
    @Category(name = "Player Size Settings", desc = "Settings for player size adjustments")
    public PlayerSizeSettings playerSizeSettings = new PlayerSizeSettings();

    @Expose
    @Category(name = "Item Data", desc = "Adds up item data to item tooltips")
    public ItemTooltipSettings itemTooltipSettings = new ItemTooltipSettings();

    @Expose
    @Category(name = "End Nodes Settings", desc = "Settings for end nodes highlighter")
    public EndNodesSettings endNodesSettings = new EndNodesSettings();

    @Expose
    @Category(name = "Dark Auction Settings", desc = "Settings for Dark Auction features")
    public DarkAuctionSettings darkAuctionSettings = new DarkAuctionSettings();

    public static class PinglessCactusSettings {

        @Expose
        @ConfigOption(name = "Pingless Cactus", desc = "Remove cactus client-side immediately when using a Cactus Knife")
        @ConfigEditorBoolean
        public boolean enabled = true;
    }

    public static class VisualTweaks {

            @Expose
            @ConfigOption(name = "Fullbright", desc = "Render the world at full brightness without changing gamma")
            @ConfigEditorBoolean
            public boolean qolFullbright = true;

            @Expose
            @ConfigOption(name = "Disable Rain", desc = "Hide rain and snow and mute rain splash sounds")
            @ConfigEditorBoolean
            public boolean qolDisableRain = true;

            @Expose
            @ConfigOption(name = "Item Rarity Display", desc = "Show visual circle indicating item rarity")
            @ConfigEditorBoolean
            public boolean qolItemRarity = true;

            @Expose
            @ConfigOption(name = "Item Rarity Opacity", desc = "Adjust how visible item rarity background is")
            @ConfigEditorSlider(minValue = 0f, maxValue = 1.0f, minStep = 0.05f)
            public float qolItemRarityOpacity = 0.6f;

            @Expose
            @ConfigOption(name = "Golden enchants", desc = "Changes the color of the maxed enchants")
            @ConfigEditorBoolean
            public boolean qolGoldenEnchants = true;

            @Expose
            @ConfigOption(name = "Hide falling blocks", desc = "Hide falling blocks")
            @ConfigEditorBoolean
            public boolean qolHideFallingBlocks = false;

            @Expose
            @ConfigOption(name = "Hide Player Armor", desc = "Hide rendered player armor, headgear, and elytra in SkyBlock")
            @ConfigEditorBoolean
            public boolean qolHidePlayerArmor = false;

            @Expose
            @SerializedName(value = "qolHideSwordOffhandShield", alternate = "qolHideAspectOffhandShield")
            @ConfigOption(name = "Hide Sword Offhand Shield", desc = "Hide the offhand shield while holding any sword or an Aspect of the Void in SkyBlock")
            @ConfigEditorBoolean
            public boolean qolHideSwordOffhandShield = true;

            @Expose
            @ConfigOption(name = "Hide Players Near NPCs", desc = "Hide other players around NPCs so you can see and click the NPC")
            @ConfigEditorBoolean
            public boolean qolHidePlayerNearNpcs = false;
    }

    public static class EtherwarpSettings {

            @Expose
            @ConfigOption(name = "Etherwarp Zoom", desc = "Zoom toward the aimed-at block with an Etherwarp Conduit or a sneaking Etherwarp-upgraded AOTE or AOTV")
            @ConfigEditorBoolean
            public boolean qolEtherwarpZoom = true;

            @Expose
            @ConfigOption(name = "Etherwarp Overlay", desc = "Highlight the block you are aiming at with Etherwarp")
            @ConfigEditorBoolean
            public boolean qolEtherwarpOverlay = true;

            @Expose
            @ConfigOption(name = "Etherwarp Text Helper", desc = "Show why Etherwarp cannot land at the crosshair target")
            @ConfigEditorBoolean
            public boolean qolEtherwarpText = true;

            @Expose
            @ConfigOption(name = "Etherwarp Overlay Color", desc = "Color of the etherwarp overlay")
            @ConfigEditorColour
            public String qolEtherwarpOverlayColor = "0:100:0:255:0";

            @Expose
            @ConfigOption(name = "Etherwarp Overlay Failed Color", desc = "Color of the failed etherwarp overlay")
            @ConfigEditorColour
            public String qolEtherwarpFailedOverlayColor = "0:100:255:0:0";

            @Expose
            @ConfigOption(name = "Etherwarp Sound", desc = "Replace the sound when a local Etherwarp lands")
            @ConfigEditorDropdown(values = {"Default", "Blaze Hurt", "Note Block Pling", "Experience Orb", "Dragon Hurt", "Cat Meow"})
            public int qolEtherwarpSound = 0;
    }

    public static class Shortcuts {

            @Expose
            @ConfigOption(name = "Wardrobe Shortcut", desc = "Open or close the Wardrobe with a keybind")
            @ConfigEditorBoolean
            public boolean qolShortcutWardrobe = false;

            @Expose
            @ConfigOption(name = "Wardrobe Slots Shortcut", desc = "Use keybinds to equip or unequip sets on the current Wardrobe page")
            @ConfigEditorBoolean
            public boolean qolShortcutSlotsWardrobe = false;

            @Expose
            @ConfigOption(name = "Wardrobe Shortcut Key", desc = "Keybind for wardrobe shortcut")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_R)
            public int qolWardrobeKey = GLFW.GLFW_KEY_R;

            @Expose
            @ConfigOption(name = "Wardrobe Slot 1 Key", desc = "Keybind for wardrobe slot 1")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_1)
            public int qolWardrobeKey1 = GLFW.GLFW_KEY_1;

            @Expose
            @ConfigOption(name = "Wardrobe Slot 2 Key", desc = "Keybind for wardrobe slot 2")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_2)
            public int qolWardrobeKey2 = GLFW.GLFW_KEY_2;

            @Expose
            @ConfigOption(name = "Wardrobe Slot 3 Key", desc = "Keybind for wardrobe slot 3")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_3)
            public int qolWardrobeKey3 = GLFW.GLFW_KEY_3;

            @Expose
            @ConfigOption(name = "Wardrobe Slot 4 Key", desc = "Keybind for wardrobe slot 4")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_4)
            public int qolWardrobeKey4 = GLFW.GLFW_KEY_4;

            @Expose
            @ConfigOption(name = "Wardrobe Slot 5 Key", desc = "Keybind for wardrobe slot 5")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_5)
            public int qolWardrobeKey5 = GLFW.GLFW_KEY_5;

            @Expose
            @ConfigOption(name = "Wardrobe Slot 6 Key", desc = "Keybind for wardrobe slot 6")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_6)
            public int qolWardrobeKey6 = GLFW.GLFW_KEY_6;

            @Expose
            @ConfigOption(name = "Wardrobe Slot 7 Key", desc = "Keybind for wardrobe slot 7")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_7)
            public int qolWardrobeKey7 = GLFW.GLFW_KEY_7;

            @Expose
            @ConfigOption(name = "Wardrobe Slot 8 Key", desc = "Keybind for wardrobe slot 8")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_8)
            public int qolWardrobeKey8 = GLFW.GLFW_KEY_8;

            @Expose
            @ConfigOption(name = "Wardrobe Slot 9 Key", desc = "Keybind for wardrobe slot 9")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_9)
            public int qolWardrobeKey9 = GLFW.GLFW_KEY_9;

            @Expose
            @ConfigOption(name = "Equipment Shortcut", desc = "Open or close the Equipment menu with a keybind")
            @ConfigEditorBoolean
            public boolean qolShortcutEq = false;

            @Expose
            @ConfigOption(name = "Equipment Shortcut Key", desc = "Keybind for Equipment shortcut")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_U)
            public int qolEqKey = GLFW.GLFW_KEY_U;

            @Expose
            @ConfigOption(name = "Warps Shortcuts", desc = "Enable warps shortcuts")
            @ConfigEditorBoolean
            public boolean qolShortcutWarps = false;

            @Expose
            @ConfigOption(name = "Warp Island Shortcut Key", desc = "Keybind for warp island")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_F7)
            public int qolShortcutWarpIs = GLFW.GLFW_KEY_F7;

            @Expose
            @ConfigOption(name = "Warp Hub Shortcut Key", desc = "Keybind for warp hub")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_F8)
            public int qolShortcutWarpHub = GLFW.GLFW_KEY_F8;

            @Expose
            @ConfigOption(name = "Warp Dungeon Hub Shortcut Key", desc = "Keybind for warp dungeon hub")
            @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_F9)
            public int qolShortcutWarpDh = GLFW.GLFW_KEY_F9;
    }

    public static class SoundTweaks {

            @Expose
            @ConfigOption(name = "Disable Jerry-chine Gun Sounds", desc = "Disable Jerry-chine gun sounds")
            @ConfigEditorBoolean
            public boolean qolDisableJerryChineGunSounds = true;

            @Expose
            @ConfigOption(name = "Disable AOTE Teleport Sounds", desc = "Disable Aspect of the End teleport sounds")
            @ConfigEditorBoolean
            public boolean qolDisableAoteSounds = false;

            @Expose
            @ConfigOption(name = "Disable Hyperion Explosion", desc = "Hide nearby explosion particles when you use Implosion or Wither Impact")
            @ConfigEditorBoolean
            public boolean qolDisableHyperionExplosions = true;

            @Expose
            @ConfigOption(name = "Disable Thunderlord Bolt", desc = "Hide lightning bolts and flashes in SkyBlock outside thunderstorms")
            @ConfigEditorBoolean
            public boolean qolDisableThunderlordBolt = true;

            @Expose
            @ConfigOption(name = "Minimum Midas Staff Animation and Sounds", desc = "Reduce Midas Staff animation and sounds")
            @ConfigEditorBoolean
            public boolean qolDisableMidaStaffAnimation = false;
    }

    public static class ItemAnimation {

            @Expose
            @ConfigOption(name = "Item Animation Toggle", desc = "Change the look of your held item")
            @ConfigEditorBoolean
            public boolean customAnimations = false;

            @Expose
            @ConfigOption(name = "Item Animation Size", desc = "Scales the size of your currently held item. Default: 0")
            @ConfigEditorSlider(minValue = -1.5f, maxValue = 1.5f, minStep = 0.05f)
            public float customSize = 0f;

            @Expose
            @ConfigOption(name = "Item Animation Scale Swing", desc = "Also scale the size of the swing animation")
            @ConfigEditorBoolean
            public boolean doesScaleSwing = true;

            @Expose
            @ConfigOption(name = "Item Animation X", desc = "Moves the held item. Default: 0")
            @ConfigEditorSlider(minValue = -1.5f, maxValue = 1.5f, minStep = 0.05f)
            public float customX = 0f;

            @Expose
            @ConfigOption(name = "Item Animation Y", desc = "Moves the held item. Default: 0")
            @ConfigEditorSlider(minValue = -1.5f, maxValue = 1.5f, minStep = 0.05f)
            public float customY = 0f;

            @Expose
            @ConfigOption(name = "Item Animation Z", desc = "Moves the held item. Default: 0")
            @ConfigEditorSlider(minValue = -1.5f, maxValue = 1.5f, minStep = 0.05f)
            public float customZ = 0f;

            @Expose
            @ConfigOption(name = "Item Animation Yaw", desc = "Rotates your held item. Default: 0")
            @ConfigEditorSlider(minValue = -180f, maxValue = 180f, minStep = 1f)
            public float customYaw = 0f;

            @Expose
            @ConfigOption(name = "Item Animation Pitch", desc = "Rotates your held item. Default: 0")
            @ConfigEditorSlider(minValue = -180f, maxValue = 180f, minStep = 1f)
            public float customPitch = 0f;

            @Expose
            @ConfigOption(name = "Item Animation Roll", desc = "Rotates your held item. Default: 0")
            @ConfigEditorSlider(minValue = -180f, maxValue = 180f, minStep = 1f)
            public float customRoll = 0f;

            @Expose
            @ConfigOption(name = "Item Animation Speed", desc = "Speed of the swing animation")
            @ConfigEditorSlider(minValue = -2f, maxValue = 1f, minStep = 0.05f)
            public float customSpeed = 0f;

            @Expose
            @ConfigOption(name = "Item Animation Ignore Haste", desc = "Use the normal swing duration as the base even with Haste or Mining Fatigue")
            @ConfigEditorBoolean
            public boolean ignoreHaste = true;

            @Expose
            @ConfigOption(name = "Item Animation Drinking Fix", desc = "With Item Animation Toggle enabled, choose vanilla drinking, bobbing only, or drinking with your item position offsets")
            @ConfigEditorDropdown(values = {"No fix", "Rotationless", "Fixed"})
            public int drinkingSelector = 2;

            @ConfigOption(name = "Reset Item Animation", desc = "Restore the default held item position, rotation, scale, and swing settings")
            @ConfigEditorButton(buttonText = "Reset")
            public transient Runnable resetItemValues = () -> {
                    customX = customY = customZ = 0.0F;
                    customYaw = customPitch = customRoll = 0.0F;
                    customSize = customSpeed = 0.0F;
                    doesScaleSwing = true;
                    ignoreHaste = true;
            };

    }

    public static class ItemSalvaging {

            @Expose
            @ConfigOption(name = "Mythic Prevention", desc = "Prevent salvaging MYTHIC items")
            @ConfigEditorBoolean
            public boolean salvageMythicPrevention = true;

            @Expose
            @ConfigOption(name = "Legendary Prevention", desc = "Prevent salvaging LEGENDARY items")
            @ConfigEditorBoolean
            public boolean salvageLegendaryPrevention = true;

            @Expose
            @ConfigOption(name = "Epic Prevention", desc = "Prevent salvaging EPIC items")
            @ConfigEditorBoolean
            public boolean salvageEpicPrevention = false;
    }

    public static class PlayerSizeSettings {

            @Expose
            @ConfigOption(name = "Small People", desc = "Render players with a smaller model")
            @ConfigEditorBoolean
            public boolean smolPeople = false;
    }

    public static class ItemTooltipSettings {

            @Expose
            @ConfigOption(name = "Show Admin Tag on Admin Items", desc = "Shows §cADMIN §7tag on admin items description")
            @ConfigEditorBoolean
            public boolean qolShowAdminTag = true;

            @Expose
            @ConfigOption(name = "Shows Stacking Counter", desc = "Shows stacking counter in the item description")
            @ConfigEditorBoolean
            public boolean qolShowStackingCounter = true;
    }

    public static class EndNodesSettings {

            @Expose
            @ConfigOption(name = "End Node Highlighter", desc = "Highlight end nodes in the end")
            @ConfigEditorBoolean
            public boolean qolEndNodeHighlighter = true;

            @Expose
            @ConfigOption(name = "End Node Color", desc = "Color of end node highlighter")
            @ConfigEditorColour
            public String endNodeColor = "0:100:0:255:0";
    }

    public static class DarkAuctionSettings {

            @Expose
            @ConfigOption(name = "Dark Auction Timer", desc = "Shows timer to the next Dark Auction")
            @ConfigEditorBoolean
            public boolean qolDAtimer = true;

            @Expose
            @ConfigOption(name = "Dark Auction Reminder", desc = "Show a title one minute before the Dark Auction, even with the timer hidden")
            @ConfigEditorBoolean
            public boolean qolDarkAhNotifier = false;

    }

    @Expose
    @Category(name = "Dark AH Timer Settings", desc = "Dark Auction timer settings")
    public DarkAuctionTimerSettings darkAuctionTimerSettings = new DarkAuctionTimerSettings();

    public static class DarkAuctionTimerSettings {

            @Expose
            @ConfigOption(name = "Scale", desc = "Scale of the Dark AH Timer")
            @ConfigEditorSlider(minValue = 0.5f, maxValue = 5.0f, minStep = 0.1f)
            public float darkAHTimerScale = 1.0f;

            @ConfigOption(name = "Edit Position", desc = "Move the Dark Auction Timer on the HUD")
            @ConfigEditorButton(buttonText = "Edit")
            public transient Runnable editDarkAHTimerPos = () ->
                    DarkAhTimer.editPosition(this.darkAhTimerPos, this.darkAHTimerScale, position -> this.darkAhTimerPos = position);

            @Expose
            public Position darkAhTimerPos = new Position(0, 0, false, false);
    }
}

