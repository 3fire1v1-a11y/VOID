# Helium Textures 2.5.0

A client-only texture mixer for Minecraft Java 1.21.11 and Fabric. Press F8.
Keep one Helium Textures JAR in the mods directory. Skyboxify is optional.

The menu bundles Poppins Regular and SemiBold. Copyright 2020 The Poppins Project Authors. See [the SIL Open Font License](meta/fonts/OFL.txt).

## Home and editing

The grid uses a 3840 × 2160 interface surface. Appearance controls the typed username greeting and local 24-hour clock independently. Those details are drawn locally on Home.
Custom skies shows six rotating previews at a time. Scroll for more and select a pack. ON or Use sky applies it. OFF returns to the active pack stack. The preview uses a day or night layer and does not simulate shader effects, terrain, or all Skyboxify weather rules.

Drag any top tab onto another position to change the navigation and scroll order. Helium remembers it between sessions.
In Textures, drag a source onto the preview to queue a change. In Pixel Studio, switch to 3D and drag a source onto the model to replace the current drawing. Undo restores the previous draft. Save & apply commits the edit.
Reset texture and Save & apply sit together at the top of Pixel Studio. Discard changes appears below the color controls while editing. To reset, click Reset texture and confirm within 4.5 seconds. Applied edits revert to active packs and saved art remains available. With only a draft, reset returns to its starting image.
Drag animation thumbnails to rearrange playback. Hold near either arrow to reach more frames. Each step retains its timing. The Paint view still shows the source texture sheet or the selected animation frame.

Press Esc or F8 to close Home. Scroll down from Home to visit Textures, Pixel Studio, Appearance, Game modes, Favorites, Custom skies and Resource packs. Scroll up to return. You can continue at the same pointer position or scroll over a page header. Pause briefly or move the pointer to scroll lists and zoom the canvas normally.

Use the same full-screen navigation on every tab. Choose Dark or White in Appearance. The home screen has a reactive dot background and shortcuts to the texture library, game modes and editor. The Home tab returns to the start screen. Menu actions are silent.

In Pixel Studio, Reset texture asks for confirmation, then removes the current override and reloads the underlying pack. Saved art stays on disk. Resetting fire resets both linked layers. Editing normal fire or soul fire in the studio applies the painted sheet and animation timing to both variants. Packs with two distinct layers keep both when selected together. Open the menu once to repair older single-layer fire exports.

## Helio and Discord

The mod works without Discord. On Windows, open Appearance → Discord and paste the public Application ID from Helio. Enable Rich Presence to show a generic activity while the menu is open. The separate Discord greeting reads the account name from local desktop Discord and fetches the avatar from Discord’s CDN. It falls back to the Discord username when a display name is missing, then to Minecraft when disconnected. Both options start off.

### Hosting Helio on Cloudflare Workers

For the existing /install command, deploy the repository with Wrangler on the Workers Free plan. The configuration contains only the Discord application ID and its public verification key. Forks must replace both values with their own. Run node tests/helio-worker.mjs on Node 24 to test locally.

In Discord Developer Portal → General Information, set Interactions Endpoint URL to the deployed HTTPS Worker URL. Save and test /install. After saving, the desktop launcher is unnecessary. Discord delivers interactions over HTTP and the bot can appear offline. To return to the desktop bot, clear that URL and restart the launcher. New Discord applications must register /install once using the desktop bot before switching.

### Hosting Helio locally

1. Create a new application named Helio at https://discord.com/developers/applications. Use a dedicated bot. The launcher syncs its global slash commands. No privileged intents are required.
2. With Python 3.12 on Windows, run helio/Start-Helio.cmd. It creates a virtual environment and installs discord.py. From the Bot tab, generate a token and enter it only at the hidden local prompt. Never share it, put it in Minecraft or commit it. For hosting, set HELIO_BOT_TOKEN as a private environment variable instead.
3. Use the invite URL printed by the launcher to add Helio to a server you manage. Keep the bot process running. Copy the public application ID into Helium.
4. Type /install and choose your Minecraft version. Helio checks the last 100 GitHub releases once per minute on demand and links the newest stable matching Fabric JAR with its GitHub checksum. The private menu expires after three minutes.
5. Close Minecraft. Download the JAR outside mods and open it with Java 21. Choose your profile’s mods folder and confirm. OneClient users can choose the folder under mods named after their profile. Existing Helium versions are replaced in place with a .previous backup. If Java opens an archive manager, use java -jar followed by the downloaded filename.

## Menu motion

Appearance → Reduced motion turns off slides, scaling and loading shimmer. It also makes scrolling immediate. The client stores `reducedMotion` in `config/weaponmixer/void.properties` and defaults to false. Fades and color feedback remain available.

The menu shows up to three notifications. Undo restores a queued texture selection, favorite, tab order or sky selection while that change is still current. Undoing a sky change uses the usual pack application process.

## Manual updates

To switch from VOID 25.x to Helium Textures V2, quit Minecraft and replace the old JAR manually. Keep only one copy. The Fabric ID and config paths stay the same. V2 uses a new release number and the older updater skips lower version numbers.

Use Home → Fetch update to check GitHub and stage a newer compatible build. Opening the menu never checks for updates. GitHub receives the request and the Helium Textures version. Helium Textures sends no player name, pack list or game settings. Only a newer matching Fabric 1.21.11 JAR is downloaded. Helium Textures checks the SHA-256 digest supplied by GitHub, mod ID, Minecraft target and version. This trusts the release publisher and GitHub. It does not authenticate a separate author signature.

OneClient profiles linked through mods/<profile> to clusters/<profile>/mods are supported. If Helium cannot identify a safe installation location, it saves the verified JAR in helium-updates under your game folder. Click Open folder, quit the game, then replace the old copy through your launcher.

When the status says Restart, quit Minecraft normally and wait for it to close before relaunching. A small Java helper waits for the game to exit and atomically replaces the JAR in place. Its filename stays the same. Check the version inside the menu. To roll back, close Minecraft, move the current JAR out of mods, and remove the .previous suffix from the backup. If an install fails, see mods/void-update.log.

### Publishing a release

The numeric GitHub repository ID goes in meta/void-repository.txt. A build without it displays Local build and never looks up an unverified repository. Forks should change this ID to their own before distributing. Bump the version in meta/fabric.mod.json, build and publish a stable release tagged vMAJOR.MINOR.PATCH with the matching Helium-Textures-MAJOR.MINOR.PATCH-fabric-1.21.11.jar attached. A commit alone does not trigger an update.

## Freehand

In Pixel Studio, select Freehand for a smooth round brush without the grid. The first freehand stroke on a smaller square static item or block expands its canvas to 256 × 256 with nearest-neighbor sampling. Undo twice to remove that stroke and restore the old size. Animated frames, interface art and larger canvases keep their resolution. Minecraft still stores the result as pixels. Use Pixels to control the pixel grid and brush shape.

Escape cancels a drag. Right drag erases. Shift drag pans. Symmetry includes mirrors and flips. Switch faces on a block to paint only one side. Each new drawing starts in Pixels mode.

## Pixel Studio drafts

Select a texture and click Edit pixels or Edit frame. When you switch textures, the previous drawing, its faces, animation edits and undo history stay in memory. Next draft cycles through other unsaved drawings. Save & apply or Discard affects only the open drawing. Save before quitting Minecraft. Drafts survive closing the menu but not a game restart.

## Animation editing

Select a texture and choose a source or close the source list with ×. Open Edit pixels. For a square item or block, Animate duplicates the current picture into a second frame. Paint that frame and use + Frame to duplicate it again. Click a thumbnail to edit it, use the arrows to step through frames, or press Play. The − and + buttons adjust the selected frame's duration in ticks (50 ms each). Delete removes the selected frame. Undo and redo include frame changes. Still exports only the selected frame. Restore cancels that choice before saving.

Save & apply writes a PNG and Minecraft animation metadata. Existing animation sheets keep their layout and timing when only painting. Adding, deleting or retiming rebuilds a vertical sheet with a maximum of 512 tiles, 16,384 pixels in height and 4,194,304 pixels total. Retiming applies to all occurrences of the selected tile. Animated textures use the front sprite. Saving replaces any custom edges or separate painted sides after confirmation.

## Texture previews

Textures shows three columns of large previews. Select a card for a two-column grid beside the pack chooser. Grid restores all three columns. Click a source to queue it. The grid, source list and enlarged preview spin automatically. UI sprites stay flat. Creative block previews use the active Minecraft inventory model, with the selected source's textures mapped onto its faces. Stairs, slabs, fences and other items sharing one sprite stay separate in search. Choosing a texture still affects all models using that sprite. Inactive packs supply textures only. Special renderers and unsupported models use simplified previews. Manual rotation is available in Pixel Studio's 3D view. No ground effect is left on close.

## Quick find

Press Ctrl+K or Cmd+K anywhere in the menu to find pages, packs, game modes and textures. Use the arrow keys and Enter to open a result, or Escape to cancel. Tab and Shift+Tab move between visible controls. On Game modes, press Ctrl+F or click search. Type an item, mode or pack name. Enter opens the first result. Click the source name between the arrows in Textures to compare available pack previews and queue one. Back returns to Game modes, where Review picks lets you remove individual changes before Save & apply.

## Studio layout

Use Paint and 3D at the top to switch views. Click the small live preview in Edges for a larger view. The color swatch copies the current hex value. The bottom bar holds Discard and Save & apply.

## Tool edges

Choose a supported sword, axe, pickaxe or other handheld tool in Textures → Edit pixels → Edges. Each bright outline pixel controls its exposed walls. The dim center and transparent background are protected. Erase an edge override to inherit the sprite color. Use Color all edges for one uniform outline. Preview with 3D and drag to turn. Reset edges and save to return to the pack model. Static square sprites up to 256 px and standard handheld model paths are supported. Saving custom edges generates an explicit item model with vanilla transforms, so custom geometry or alternate model paths may conflict.

## Face painting

Choose a supported cube or log in Textures → Edit pixels. Select a face thumbnail or click a visible face in 3D to open its flat canvas. Drag to rotate. Copy face to… sends the active image to another side. Copy to all faces keeps the six sides independently editable. Static square textures up to 1024 px are supported for indexed cube and column models. Flat items and custom shapes use the normal sprite tools.

Favorites appear first in Game modes. Ctrl+F focuses local search. After a texture choice, use Undo in the notification to restore the previous queue before applying. Smooth dragging also controls short selection effects.

## UI textures

Open Textures → UI to browse Minecraft 1.21.11 buttons, HUD sprites, inventory sheets, menus and other interface artwork. Select any card and change its source to queue just that image. Each button state is separate. To take a whole theme, open Textures → Sources → UI on a pack and click Queue all UI. This queues every supported UI image from that pack, even when searching, replacing pending choices for those paths. Customize individual choices before Save & apply. Missing images retain their existing source. This changes Minecraft interface artwork, not Helium Textures's own layout, custom fonts, mod-specific screens or old widgets.png sheets.

## Controls

- Open Textures. Pick Creative, UI or a game mode, then choose a card. Scroll down through Creative, UI, Saved and the game modes through Legacy DiaSMP. Click the sidebar to jump to a section. Appearance → Auto-hide sidebar makes more room for textures. Hover the left edge to slide the sidebar back into view. Sources and sky packs also scroll continuously. The top navigation and dotted background stay in place as sections change. Grid closes the detail view. Use the source arrows or scroll over the source name to queue a texture. In a specific pack, the matching pack is preselected in the drawer. Choose as many as you want, then use Save & apply once. Right-click a checked card to undo that pick, or right-click an applied card to queue disabling the override. Clear picks in the grid clears the draft after confirmation. Pending choices survive closing the menu during this client session and are forgotten when you quit Minecraft. Pixel studio saves and sky changes are separate. Saving artwork for a pending texture replaces that pick.
- Choose Sources to browse a single pack, or use the arrows below the preview. The number in each card is the number of matching local packs.
- Animations previews standard Minecraft PNG sheets with animation metadata. Stages cycles through related sprites for inspection. In game, Minecraft controls which state or face appears. All stages applies the available files together. Base only applies the first available part. Custom model scripts and arbitrary filenames are outside this naming-based system.
- Pixel studio supports Pick or middle-click to sample a pixel. Copy hex copies #RRGGBB. Pick also sets the brush opacity. Click the Appearance color swatch to copy a menu color. Click Discard twice to revert an unsaved drawing.
- Appearance includes Smooth dragging for tabs, source thumbnails, animation frames, model rotation, sliders, the color wheel and canvas panning. Brush strokes and timeline scrubbing remain precise.
- In Custom skies, switch Native sky to 512× faces for 3 by 2 sky atlases. Helium Textures exports six 512 by 512 faces per layer. Original packs are unchanged. Other sky layouts retain their original resolution. Skyboxify handles OptiFine or MCPatcher world0 layers when installed.
- Settings and custom art live in config/weaponmixer. Helium Textures writes its own resource pack under resourcepacks/Weapon Mixer - Generated.

## Creative

In a world, the Creative browser reads the vanilla groups and their display and search variants. Game modes switches the sidebar shortcuts back to PvP. Without a loaded world the browser uses the vanilla item index. The displayed count includes items appearing in more than one group.

Close the source drawer to view a larger preview. The lower left shows the texture name and lets you cycle parts for items with multiple textures. Shared sprites change every model that uses them. Tints, enchantments, banner patterns and player skins can also depend on game data. Helium Textures does not replace those components.

The generated meta/creative-items.txt is included. To refresh it, run python index_creative.py PATH_TO_EXTRACTED_CLIENT/assets/minecraft from this directory. The script reads only model and texture identifiers from a local client.

## Build from source

1. Install a JDK 21 with java and javac on PATH and Python 3.10 or later.
2. Launch Minecraft Java 1.21.11 with Fabric Loader 0.18.4 once using the standard Minecraft launcher. The build reads the version metadata, libraries and Fabric intermediary game JAR. Set MC_DIR if your .minecraft folder is elsewhere.
3. From this extracted directory run python build.py. The script looks for Tiny Remapper 0.15.0, Mapping IO 0.8.0 and ASM 9.10.1 in the Gradle cache. It downloads missing build tools from Fabric Maven and Maven Central into build/tools. It does not install or launch the mod.
4. Find Helium-Textures-2.5.0-fabric-1.21.11.jar in build. Source files are under src/mix. Resources and Fabric metadata are in meta.

## License and credits

The original Helium Textures code is MIT licensed. See LICENSE. Yarn mappings for 1.21.11 are from FabricMC under CC0 (https://github.com/FabricMC/yarn). The text indexes list resource names. No Minecraft game binaries or third-party texture packs are bundled.
