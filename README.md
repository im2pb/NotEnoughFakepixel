# NotEnoughFakepixel

![NEF](1.8.9/src/main/resources/assets/notenoughfakepixel/logo.png)

This is a remaster of NotEnoughFakepixel mod from GinaFro.

<div align="center">
    <a href="https://discord.gg/xjFy4GQmbp" target="_blank">
        <img alt="Discord" src="https://img.shields.io/discord/1318248790452342784?style=for-the-badge&logo=github&logoColor=white&color=008b8b">
    </a>
     <a href="https://github.com/davidbelesp/NotEnoughFakepixel/graphs/contributors" target="_blank">
        <img alt="GitHub contributors" src="https://img.shields.io/github/contributors-anon/davidbelesp/NotEnoughFakepixel?style=for-the-badge&color=008b8b">
    </a>
    <a href="https://deepwiki.com/davidbelesp/NotEnoughFakepixel"><img src="https://deepwiki.com/badge.svg" alt="Ask DeepWiki"></a>
    <a href="https://github.com/davidbelesp/NotEnoughFakepixel/releases" target="_blank">
       <img alt="GitHub Downloads (all assets, all releases)" src="https://img.shields.io/github/downloads/davidbelesp/NotEnoughFakepixel/total?style=for-the-badge&color=008b8b">
    </a>
</div>

<div align="left">

## Minecraft versions

| Project | Mod loader | Build requirements | Status |
| --- | --- | --- | --- |
| [`1.8.9/`](1.8.9/) | Forge | JDK 17 for Gradle and a Java 8 toolchain | Existing mod with the features listed below |
| [`1.21.1/`](1.21.1/) | Fabric | JDK 21 | Configuration GUI available. Gameplay features are still being ported. |

Open either version folder as a Gradle project. From that folder, run `.\gradlew.bat build` on Windows or `bash ./gradlew build` on macOS or Linux. The JAR is written to that project's `build/libs/` directory.

In IntelliJ IDEA, open the repository folder to use the shared run configurations. If the Gradle tool window does not list both builds, import `1.8.9/build.gradle.kts` and `1.21.1/build.gradle.kts` as Gradle projects. Use each project's Gradle wrapper and set the Gradle JVM to JDK 21. Select **Forge 1.8.9 Client** or **Fabric 1.21.1 Client** in the Run dropdown. The first launch downloads the game's assets and runtime libraries.

If you open a version folder as its own project, run `runForgeClient` for Forge or `runClient` for Fabric from its Gradle tool window. Pass `-PdevAuth=true` for Microsoft sign-in.

For servers that require a signed-in account, select **Forge 1.8.9 Client (Microsoft Sign-In)** or **Fabric 1.21.1 Client (Microsoft Sign-In)**. Both configurations enable DevAuth. Open the Microsoft sign-in link from IntelliJ's Run console when prompted. Use the standard client configurations for local testing.

If DevAuth reports `No account specified` on first setup, uncomment `defaultAccount = "main"` in its `config.toml` and run the configuration again. On Windows that file is in `%USERPROFILE%\.devauth`.

In the 1.21.1 Fabric client, install **Fabric API** and open the configuration GUI with **P**, `/nef`, or `/notenoughfakepixel`. To open with a search, use a command such as `/nef Dungeons`. Settings are saved to `config/notenoughfakepixel.json` when the screen closes. The menu includes the legacy categories and editable settings. Use `/nef Debug` to find the debug loggers.

### Registering Fabric features

Add features under `com.nef.notenoughfakepixel` and use the annotations in `env.registers`.

- `@RegisterEvents` goes on a class that implements `ClientModInitializer`. Attach Fabric event callbacks in `onInitializeClient()`.
- `@RegisterCommand` goes on a class that implements `ClientCommandRegistrationCallback`. Add your commands in `register()`.
- `@RegisterKeybind` goes on an initialized static `KeyBinding` field.
- `@RegisterInstance` goes on an initialized static field holding a feature that implements either callback interface. Use it for singletons or constructors with arguments.

Classes registered directly need a no-argument constructor. [ClientConfig](1.21.1/src/main/java/com/nef/notenoughfakepixel/config/ClientConfig.java) shows how to register events, commands, and a keybind on one feature.

## License
This project is licensed under the GNU Lesser General Public License v3.0 or later (LGPL-3.0-or-later).
See the [LICENSE](LICENSE) file for details.

## Features

<!-- port-progress:start -->

![1.21 port progress (100.0%)](https://progress-bar.xyz/100/?scale=100&width=350&progress_color=338b33) `238/238 features`

<!-- port-progress:end -->

### Quality of life

| Subcategory | Feature | 1.8.9 | 1.21 |
| --- | --- | --- | --- |
| General | Alerts | X | X |
| General | Aliases | X | X |
| General | Disable block breaking particles | X | X |
| General | Full block lever | X | X |
| General | Block placing items | X | X |
| General | Show unclaimed Jacob rewards | X | X |
| General | Spider's den relic waypoints | X | X |
| General | Etherwarp overlay | X | X |
| General | Etherwarp sounds | X | X |
| General | Hide flaming fists | X | X |
| General | Hide player armor | X | X |
| General | Hide dead mobs | X | X |
| General | Hide falling blocks | X | X |
| General | Item animations | X | X |
| General | Small People | X | X |
| General | Reforge helper | X | X |
| General | Disable Hyperion Explosions | X | X |
| General | Disable Thunderlord enchantment bolts | X | X |
| General | No Hurt camera animation | X | X |
| General | Golden enchants | X | X |
| General | Fullbright | X | X |
| General | Disable Potion Effects in inventory | X | X |
| General | Middle click on Menus | X | X |
| General | Disable sounds from Jerry-chine gun and AOTE | X | X |
| General | Midas Staff minimal animation and sounds | X | X |
| General | Wardrobe key shortcut | X | X |
| General | Equipment key shortcut | X | X |
| General | Abiphone Panel with configurable keybind | X | X |
| General | Global Hide Players | X | X |
| General | Hide players close to NPCs | X | X |
| General | Show Ender Nodes | X | X |
| General | Visual item cooldowns | X | X |
| General | Disable Enderman teleporting | X | X |
| General | Full block buttons | X | X |
| General | Highlight active wardrobe slot | X | X |
| General | Smooth AOTE teleport | X | X |
| General | Pingless cactus | X | X |
| General | Disable rain | X | X |
| General | Item rarity backgrounds | X | X |
| General | Etherwarp zoom | X | X |
| General | Etherwarp text helper | X | X |
| General | Wardrobe slot shortcuts | X | X |
| General | Island, Hub, and Dungeon Hub warp shortcuts | X | X |
| General | Drinking animation fixes | X | X |
| General | Salvage protection by item rarity | X | X |
| General | Admin item tooltip tags | X | X |
| General | Stacking enchantment counters | X | X |
| General | Dark Auction timer | X | X |
| General | Dark Auction reminder | X | X |
| Chat | Configurable chat history | X | X |
| Chat | Disable Friend > joined messages | X | X |
| Chat | Disable Info & Watchdog messages | X | X |
| Chat | Disable selling ranks messages | X | X |
| Chat | Disable zombie rare drop messages | X | X |
| Chat | Disable server announcements | X | X |
| Chat | Disable game invite spam | X | X |

### Inventory and items

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Inventory Search Bar with empty and nonmatching slot dimming | X | X |
| Item Protection by SkyBlock item UUID | X | X |

### Farming

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| 1.12 Crop height | X | X |

### Garden

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Pests overlay | X | X |
| Visitors overlay | X | X |
| Crop milestone overlay | X | X |
| Pest plot grid | X | X |
| Pest finder with boxes and tracers | X | X |
| Vacuum pests bag count | X | X |

### Fishing

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Fishing countdown | X | X |
| Fishing notifier for Legendary Sea Creatures | X | X |
| Notifier for Trophy Fishing | X | X |
| Incoming bite alert | X | X |
| Slug mode | X | X |

### Dungeons

| Subcategory | Feature | 1.8.9 | 1.21 |
| --- | --- | --- | --- |
| General | Custom Leap GUI | X | X |
| General | Custom Terminal GUI | X | X |
| General | Blood ready title | X | X |
| General | Blood Mob Highlight (boxes or outlines on Forge, colored glow on Fabric) | X | X |
| General | Boulder Solver | X | X |
| General | Silverfish Solver | X | X |
| General | Wither doors highlight | X | X |
| General | Teleport maze Solver | X | X |
| General | Terminal waypoints | X | X |
| General | Custom S+ message | X | X |
| General | Spirit bow tracer | X | X |
| General | Dungeon Map | X | X |
| General | Dungeon Map Player Names with a hold key and an always-show option | X | X |
| General | Dungeon Personal Bests (`/pb`) | X | X |
| General | Hide Leaping Sword cobwebs | X | X |
| General | Three Weirdos Solver | X | X |
| General | Auto close secret chests | X | X |
| General | "Unable to locate sign" hidden | X | X |
| General | S+ reminder | X | X |
| General | Score overlay | X | X |
| General | Secret overlay | X | X |
| General | Wither and Blood key tracers | X | X |
| General | Mute irrelevant dungeon messages | X | X |
| General | Dungeon salvage protection | X | X |
| General | Correct Livid finder | X | X |
| General | Highlight opened Croesus chests | X | X |
| General | Spirit Leap announcements | X | X |
| General | S notifier | X | X |
| General | Simple score overlay | X | X |
| General | Paul-aware score calculation | X | X |
| General | Item secret and Wither Essence highlights | X | X |
| Starred mobs | Starred mob display | X | X |
| Starred mobs | Fel position display | X | X |
| Starred mobs | Bat position display | X | X |
| Starred mobs | Starred mob ESP | X | X |
| Floor 7 | Terminal solvers | X | X |
| Floor 7 | Terminal tracker | X | X |
| Floor 7 | Box withers | X | X |
| Floor 7 | Hide incorrect terminal slots | X | X |
| Floor 7 | Prevent terminal misclicks | X | X |
| Floor 7 | Hide terminal tooltips | X | X |
| Floor 7 | First Device Solver | X | X |
| Floor 7 | Third Device Solver | X | X |
| Master Mode 7 | M7 dragon highlight | X | X |
| Master Mode 7 | M7 relic waypoints | X | X |
| Master Mode 7 | Dragon statue distance boxes | X | X |
| Puzzle Solvers | Creeper Solver | X | X |
| Puzzle Solvers | Water Solver | X | X |

### Mining

| Subcategory | Feature | 1.8.9 | 1.21 |
| --- | --- | --- | --- |
| General | Drill Animation Reset FIX | X | X |
| General | Mining Ability ready notifier | X | X |
| General | Dwarven waypoints | X | X |
| Mining Overlay | Drill Fuel Overlay | X | X |
| Mining Overlay | Mining Ability cooldown Overlay | X | X |
| Mining Overlay | Commissions Overlay | X | X |
| Mining Overlay | Mithril Powder Overlay | X | X |
| Mining Overlay | Puzzler NPC Solver | X | X |
| Mining Overlay | Gemstone Powder Overlay | X | X |
| Crystal Hollows | Crystal Hollows Map | X | X |
| Crystal Hollows | Crystal Hollows Waypoints | X | X |
| Crystal Hollows | FullBlock glass panes | X | X |
| Crystal Hollows | Treasure Found notifier | X | X |
| Crystal Hollows | Precursor City Overlay | X | X |
| Crystal Hollows | Automaton Overlay | X | X |
| Crystal Hollows | Metal Detector Guesser | X | X |
| Crystal Hollows | Worm Notifier | X | X |
| Crystal Hollows | Mines of Divan Overlay | X | X |
| Crystal Hollows | Treasure chest particle helper | X | X |
| Crystal Hollows | Worm spawn timer | X | X |
| Crystal Hollows | Heat notifier | X | X |
| Crystal Hollows | Chest tracker | X | X |
| Dwarven Mines | Reveal invisible Ghosts | X | X |
| Dwarven Mines | Suppress Don Espresso messages | X | X |

### Experimentation Table

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Chronomatron solver | X | X |
| Ultrasequencer solver | X | X |
| Prevent missclicks | X | X |
| Superpairs solver | X | X |
| Hide Experimentation tooltips | X | X |

### Chocolate Factory

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Highlight the best Chocolate Factory upgrade | X | X |
| Hoppity's hunt eggs waypoints | X | X |
| New Egg notifier | X | X |
| New Egg timer | X | X |

### Crimson Isle

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Bosses notifier | X | X |
| Ashfang helper & overlay | X | X |
| Crimson Isle Waypoints | X | X |
| Ashfang and Gravity Orb waypoints | X | X |
| Ashfang minion hitboxes | X | X |
| Ashfang chat and sound filters | X | X |
| Ashfang hit sound | X | X |

### Diana

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Burrow guess | X | X |
| Warp keybind | X | X |
| Burrow waypoints | X | X |
| Gaia construct helper | X | X |
| Siamese Lynx helper | X | X |
| Minos Inquisitor party chat & waypoint | X | X |
| Inquisitor Outline | X | X |
| Burrow guess tracer | X | X |
| Burrow waypoint labels and tracers | X | X |
| Warp helper | X | X |
| Diana waypoint sounds | X | X |
| Mute Diana explosion sounds | X | X |
| Hide Ancestral Spade cooldown messages | X | X |

### Slayers

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Voidgloom Seraph beacon waypoint | X | X |
| Miniboss spawn alert | X | X |
| Slayer health display | X | X |
| Slayer boss time | X | X |
| Blaze pillar title | X | X |
| Blaze attunements | X | X |
| Faster Maddox calling | X | X |
| Slayer progress overlay | X | X |
| Slayer miniboss hitboxes | X | X |
| Slayer boss hitboxes and outlines | X | X |
| Voidgloom beacon tracer | X | X |
| Voidgloom beacon notifier | X | X |

### Waypoints

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Fairy soul waypoints | X | X |
| Global waypoint toggle | X | X |
| Fairy soul progress reset | X | X |
| Jerry Island gift waypoints | X | X |
| St. Jerry waypoint | X | X |

### Slot Locking

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Slot locking & binding | X | X |
| Bound-slot drop protection | X | X |
| Item swap drop delay | X | X |
| Slot lock sounds | X | X |

### Overlays

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Equipment overlay | X | X |
| Custom health, mana, XP, speed, and defense bars | X | X |
| Hide the vanilla action bar and HUD icons | X | X |

### Accessories

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Missing Accessories GUI | X | X |

### Pets

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Show current pet in pet menu | X | X |
| Pet tracker | X | X |
| Pets menu shortcut | X | X |

### Misc

| Feature | 1.8.9 | 1.21 |
| --- | --- | --- |
| Always sprint | X | X |
| Copy chat message | X | X |
| Scrollable tooltips | X | X |
| Terminal simulator (`/termsim`) | X | X |
| Mod sounds toggle | X | X |

### Performance

| Option | 1.8.9 | 1.21 |
| --- | --- | --- |
| Enable Low-End Optimizations | X | X |
| SkyBlock Only | X | X |
| Disable Custom Entity Highlights | X | X |
| Maximum FPS Dungeon Entity Culling (Ultra Dungeon Performance) | X | X |
| Limit Particles | X | X |
| Particles Per Tick | X | X |
| Reduce Block Render Detail | X | X |
| Cull Decorative Entities | X | X |
| Decorative Entity Distance | X | X |
| Reduce Block Entity Detail | X | X |
| Block Entity Distance | X | X |
| Disable Entity Shadows | X | X |
| Force Fast Graphics | X | X |

Ultra Dungeon Performance is off by default and can be enabled independently of Low-End Optimizations.

### 1.21 Specific features

| Feature  | 1.21 |
| --- | --- |
| Hide Shield Off-hand | X |


### Debug

| Subcategory | Feature | 1.8.9 | 1.21 |
| --- | --- | --- | --- |
| General | Chat and console debug logs | X | X |
| General | Force Pojav | X | X |
| General | Copy hovered item NBT | X | X |
| General | SkyBlock change tracing | X | X |
| General | Sound debug logging | X | X |
| General | Trace outside SkyBlock | X | X |
| Loggers | Log location | X | X |
| Loggers | Log gamemode and SkyBlock status | X | X |
| Loggers | Log scoreboard | X | X |
| Loggers | Show held item SkyBlock ID | X | X |
| Loggers | Log loaded SkyBlock data | X | X |
| Loggers | Copy Fairy Souls API data | X | X |
| Loggers | Trigger the worm spawn timer | X | X |
| Loggers | Log tab list | X | X |
| Loggers | Copy loaded SkyBlock data | X | X |
| Loggers | Log client environment | X | X |

### Dev-related

| Subcategory | Feature | 1.8.9 | 1.21 |
| --- | --- | --- | --- |
| N/A | Version management | X | X |
| N/A | Update notifier | X | X |
| N/A | Optifine/Sodium | X | X |
| N/A | Message alerts | X | X |
| N/A | Repository Handler | X | X |


</div>
