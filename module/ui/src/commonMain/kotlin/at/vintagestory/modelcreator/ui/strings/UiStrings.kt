// Externalized UI string catalog for the Compose shell.
//
// Mechanism: every user-visible string lives in the English resource map below and is exposed as a
// typed property on [UiStrings].  Compose Multiplatform's raw `Res.string.*` properties were not used
// because the generated `Res` package in this module is `vsmodelcreator.ui.generated.resources`, which
// the project's no-wildcard-import lint rule does not exempt, and because non-composable shell state
// (dialogs, menu models, status messages) needs to read labels without a composition.  Document field
// names stay untranslated because they are the game's contract rather than chrome.
//
// Icons and the bundled font live under `src/commonMain/composeResources/drawable` and
// `src/commonMain/composeResources/font`, copied from the repository `assets/` directory (see
// `module/ui/RESOURCES.md`).  `smallcube-gray.png` was renamed `smallcube_gray.png` because Compose
// resource names cannot contain hyphens.
package at.vintagestory.modelcreator.ui.strings

import androidx.compose.runtime.Composable
import at.vintagestory.modelcreator.ui.l10n.FALLBACK_LOCALE_TAG
import at.vintagestory.modelcreator.ui.l10n.LocalAppLocale
import at.vintagestory.modelcreator.ui.l10n.matchUiLanguage

/**
 * Typed English catalog of every UI label, tooltip, dialog line, and status message in the shell.
 *
 * The typed properties and parameterized helpers return the English baseline so non-composable callers
 * keep working without a composition.  Locale-aware lookups go through [catalogFor], [text], or the
 * composable [localized] helper, which match a BCP-47 tag against [catalogsByLanguage] and fall back to
 * English when no shipped catalog matches.
 */
object UiStrings {
	private val catalog: Map<String, String> =
		mapOf(
			"app.title" to "Vintage Story Model Creator",
			"app.untitled" to "(untitled)",
			"menu.file" to "File",
			"menu.edit" to "Edit",
			"menu.view" to "View",
			"menu.project" to "Project",
			"menu.tools" to "Tools",
			"menu.export" to "Export",
			"menu.help" to "Controls & Credits",
			"menu.submenu.collapsed" to ">",
			"menu.submenu.expanded" to "v",
			"menu.new" to "New",
			"menu.new.tooltip" to "New Model",
			"menu.open" to "Open...",
			"menu.open.tooltip" to "Open JSON",
			"menu.import" to "Import...",
			"menu.import.tooltip" to "Import JSON into existing file",
			"menu.save" to "Save...",
			"menu.save.tooltip" to "Save JSON",
			"menu.saveAs" to "Save as...",
			"menu.saveAs.tooltip" to "Save JSON",
			"menu.texturePath" to "Set Texture base path...",
			"menu.texturePath.tooltip" to "Set the base path to look for textures",
			"menu.shapePath" to "Set Shape base path...",
			"menu.shapePath.tooltip" to "Set the base path to look for backdrop models",
			"menu.colorPath" to "Set Color config path...",
			"menu.colorPath.tooltip" to "Set the path for the color config",
			"menu.exit" to "Exit",
			"menu.exit.tooltip" to "Exit Application",
			"menu.undo" to "Undo",
			"menu.undo.tooltip" to "Undo the last action",
			"menu.redo" to "Redo",
			"menu.redo.tooltip" to "Redo the last action",
			"menu.addCube" to "Add cube",
			"menu.addCube.tooltip" to "Add new cube",
			"menu.addFace" to "Add face",
			"menu.addFace.tooltip" to "Add single face",
			"menu.repositionWhenReparented" to "Keep reparented Elements in place",
			"menu.repositionWhenReparented.tooltip" to "When performing a drag&drop operation, the editor attempts to keep the element in place by changing its position and rotation. This setting disables that attempt.",
			"menu.showGrid" to "Show Grid + Compass",
			"menu.showGrid.tooltip" to "Toggles the voxel grid and compass overlay",
			"menu.uvShowNames" to "Show element names in UV editor",
			"menu.uvShowNames.tooltip" to "When enabled, displays the name of the element in the UV editor",
			"menu.showShade" to "Show element shade",
			"menu.showShade.tooltip" to "When disabled, element shade is disabled",
			"menu.renderTextures" to "Render Textures",
			"menu.renderTextures.tooltip" to "Toggles textured rendering",
			"menu.renderTransparency" to "Render Texture Transparency",
			"menu.renderTransparency.tooltip" to "Toggles transparent rendering",
			"menu.darkMode" to "Dark Mode",
			"menu.darkMode.tooltip" to "Turn on dark mode",
			"menu.elementTreeHeight" to "Element tree height...",
			"menu.elementTreeHeight.tooltip" to "The height of the element tree on the right hand side",
			"menu.windPreview" to "Wind preview mode",
			"menu.windPreview.tooltip" to "Makes elements sway if configured so. The sway is not the same as in game.",
			"menu.windOff" to "Off",
			"menu.windSelected" to "Only selected element",
			"menu.windAll" to "All elements",
			"menu.unlockAngles" to "Unlock all Angles",
			"menu.unlockAngles.tooltip" to "Disabling this allows angle stepping of single degrees. Suggested to unlock this only for entities.",
			"menu.entityTextureMode" to "Entity Texturing Mode",
			"menu.entityTextureMode.tooltip" to "When creating entities, it is often more useful to use only a single texture and have the uv boxes unwrap side by side.",
			"menu.textureSize" to "Texture Size...",
			"menu.textureSize.tooltip" to "The size of the textured preview in the UV pane when no texture is loaded",
			"menu.roundUvMode" to "Round UV Mode",
			"menu.roundUvMode.tooltip" to "Rounds the auto-uv-unwrap to the closest desired pixel density to minimize stretching and squeezing of pixels",
			"menu.saratyMode" to "Saraty Mode",
			"menu.saratyMode.tooltip" to "Changes the auto-uv-unwrap feature to be more Saraty-compatible",
			"menu.saveDisabledFaces" to "Save disabled faces",
			"menu.saveDisabledFaces.tooltip" to "Whether disabled faces also get saved to file.",
			"menu.autoreloadTextures" to "Autoreload changed textures",
			"menu.autoreloadTextures.tooltip" to "Automatically reloads a texture if the file has been modified",
			"menu.reloadTextures" to "Reload textures now",
			"menu.reloadTextures.tooltip" to "Reloads textures now",
			"menu.setBackdrop" to "Set backdrop...",
			"menu.setBackdrop.tooltip" to "Set a model as a backdrop",
			"menu.clearBackdrop" to "Clear backdrop",
			"menu.clearBackdrop.tooltip" to "Remove the backdrop again",
			"menu.setMountBackdrop" to "Set mount backdrop...",
			"menu.setMountBackdrop.tooltip" to "Set a model as a mount backdrop",
			"menu.clearMountBackdrop" to "Clear mount backdrop",
			"menu.clearMountBackdrop.tooltip" to "Remove the mount backdrop again",
			"menu.resizeElement" to "Resize Element",
			"menu.resizeElement.tooltip" to "Resize a cube, including child elements",
			"menu.randomizeTexture" to "Randomize Texture",
			"menu.randomizeTexture.tooltip" to "Assign a random UV to element(s)",
			"menu.randomizeSelected" to "Selected Element",
			"menu.randomizeSelected.tooltip" to "Randomizes an element texture",
			"menu.randomizeSelectedChildren" to "Selected Element+Children",
			"menu.randomizeSelectedChildren.tooltip" to "Randomizes an element texture, including child elements",
			"menu.randomizeAll" to "All Elements",
			"menu.randomizeAll.tooltip" to "Randomizes all element textures",
			"menu.deleteUnusedTextures" to "Delete unused textures",
			"menu.deleteUnusedTextures.tooltip" to "Remove textures from the model file that are not used",
			"menu.generateSnowLayer" to "Generate Snow Layer",
			"menu.generateSnowLayer.tooltip" to "Attempts to generate a snow layer on all horizontal faces",
			"menu.unwrapAllUvs" to "Unwrap all UVs",
			"menu.unwrapAllUvs.tooltip" to "Attempts to unwrap all uvs onto a texture without overlap",
			"menu.reloadColorConfig" to "Reload Color Config",
			"menu.reloadColorConfig.tooltip" to "Reloads the color config file",
			"menu.reduceDecimals" to "Reduce decimals",
			"menu.reduceDecimals.tooltip" to "Round all element positions and sizes to one decimal point",
			"menu.rotate90" to "Rotate 90 degrees",
			"menu.rotate90.tooltip" to "Rotates the selected elements by 90 degrees",
			"menu.rotateClockwise" to "Clockwise",
			"menu.rotateAntiClockwise" to "Anti-clockwise",
			"menu.autoWind" to "Auto-Guess Wind mode",
			"menu.autoWind.tooltip" to "Tries to guess the correct wind mode and wind data on all elements",
			"menu.autoWindNormal" to "Normal wind",
			"menu.autoWindWeak" to "Weak wind",
			"menu.autoWindBend" to "Bend",
			"menu.autoWindTallBend" to "Tall Bend",
			"menu.autoWindWeakNoBend" to "Weakwind No Bend",
			"menu.autoWindWeakBend" to "Bend + Weak wind on single faces",
			"menu.autoWindAllOff" to "Disable all wind modes",
			"menu.autoWindExtraWeak" to "Extra Weak wind",
			"menu.countTriangles" to "Count triangles",
			"menu.countTriangles.tooltip" to "Count amount of triangles used in this model",
			"menu.autoAnimationCodes" to "Autogenerate animation codes",
			"menu.autoAnimationCodes.tooltip" to "Lowercases animation names, replaces spaces with dashes, and sets every animation code to that value",
			"menu.exportUvMap" to "Export UV Map...",
			"menu.exportUvMap.tooltip" to "Lets you export a UV map when in single texture mode",
			"menu.saveScreenshot" to "Save Screenshot to Disk...",
			"menu.saveScreenshot.tooltip" to "Save screenshot to disk.",
			"menu.imgurLink" to "Get Screenshot as Imgur Link",
			"menu.imgurLink.tooltip" to "Get an Imgur link of your screenshot to share.",
			"menu.imgurClientId" to "Set Imgur Client ID...",
			"menu.imgurClientId.tooltip" to "Set the Imgur client id used for screenshot uploads.",
			"menu.exportGif" to "Export Current Animation as GIF...",
			"menu.exportGif.tooltip" to "Export current animation as GIF.",
			"menu.exportPng" to "Export Current Animation as individual PNG files...",
			"menu.exportPng.tooltip" to "Export current animation as PNGs.",
			"menu.controls" to "Controls",
			"menu.controls.tooltip" to "Some useful controls",
			"menu.credits" to "Credits",
			"menu.credits.tooltip" to "Who made this tool",
			"panel.leftKeyframes" to "Animations and keyframes",
			"panel.uvEditor" to "UV Editor",
			"panel.elementTree" to "Element Tree",
			"panel.cubeTab" to "Cube",
			"panel.faceTab" to "Face",
			"panel.keyframeTab" to "Keyframe",
			"panel.attachmentTab" to "P",
			"panel.elementName" to "Element name",
			"panel.addElement" to "Add element",
			"panel.removeElement" to "Remove element",
			"panel.duplicateElement" to "Duplicate element",
			"tooltip.treeAdd" to "New Element",
			"tooltip.treeRemove" to "Remove Element",
			"tooltip.treeDuplicate" to "Duplicate Element",
			"tooltip.elementName" to "Element Name",
			"tooltip.keyframesAddRemove" to "Add/Remove Animation",
			"tooltip.keyframesDuration" to "Duration in Frames",
			"tooltip.keyframesPlayPause" to "Play/Pause",
			"tooltip.keyframesPrevious" to "Previous Frame",
			"tooltip.keyframesNext" to "Next Frame",
			"tooltip.keyframesDelete" to "Delete Frame",
			"tooltip.keyframesDuplicate" to "Duplicate Frame",
			"tooltip.keyframesMoveLeft" to "Move frame to the left",
			"tooltip.keyframesMoveRight" to "Move frame to the right",
			"tooltip.faceTextureClear" to "Clears the texture from this face. Hold Shift to clear all faces",
			"tooltip.faceTextureCopy" to "Copies the texture on this face to clipboard",
			"tooltip.faceTexturePaste" to "Pastes the clipboard texture to this face. Hold Shift to paste to all faces",
			"tooltip.attachmentAdd" to "New Element",
			"tooltip.attachmentRemove" to "Remove Element",
			"panel.stub.tree" to "Element tree panel (stub)",
			"panel.stub.leftKeyframes" to "Left keyframes panel (stub)",
			"panel.stub.uvEditor" to "UV editor panel (stub)",
			"panel.stub.element" to "Element panel (stub)",
			"panel.stub.elementSize" to "Element size panel (stub)",
			"panel.stub.elementPosition" to "Element position panel (stub)",
			"panel.stub.elementRotationOrigin" to "Element rotation origin panel (stub)",
			"panel.stub.elementRotation" to "Element rotation panel (stub)",
			"panel.stub.elementProperties" to "Element properties panel (stub)",
			"panel.stub.face" to "Face panel (stub)",
			"panel.stub.elementUv" to "Element UV panel (stub)",
			"panel.stub.faceUv" to "Face UV panel (stub)",
			"panel.stub.faceTexture" to "Face texture panel (stub)",
			"panel.stub.faceProperties" to "Face properties panel (stub)",
			"panel.stub.rightKeyframes" to "Right keyframes panel (stub)",
			"panel.stub.keyframeOffset" to "Element keyframe offset panel (stub)",
			"panel.stub.keyframeRotation" to "Element keyframe rotation panel (stub)",
			"panel.stub.attachmentPoints" to "Attachment points panel (stub)",
			"panel.stub.attachmentPointPos" to "Attachment point position panel (stub)",
			"panel.stub.attachmentPointRot" to "Attachment point rotation panel (stub)",
			"panel.stub.animationSelector" to "Animation selector (stub)",
			"panel.stub.textureDialog" to "Texture dialog (stub)",
			"dialog.quickControls.title" to "Quick Controls",
			"dialog.controls.body" to "Drag&Drop of files:\n- Drop in model json files to open them\n- Drop in a png file to the center pane to import a texture\n\nUV Panel (Left):\n- Hold left mouse button to move UV rectangles\n- Hold right mouse button to resize UV rectangles (disables auto-uv)\n\nModel Pane (Middle):\n- Hold left mouse button to move the camera\n- Hold right mouse button to rotate the camera\n- Use the mouse wheel or +/- keys to zoom in/out\n- Use the arrow keys or Pg Up/Pg Down to move a selected element\n- Hold CTRL and click the left mouse button to select a cube\n- Hold CTRL and hold the left mouse button to move a cube\n- Hold CTRL and hold the right mouse button to resize a cube\n\nElement Tree Pane (Right):\n- Drag and drop elements to reorder them\n- Click on the cube icon to hide them\n\nCube Properties Pane (Right):\n- Hold SHIFT and click on any arrows to modify in increments of 0.1\n- Hold CTRL and click on cube position arrows to not move the origin\n- Focus position/origin/size fields and use the mouse wheel to modify in -1/+1 steps\n\nFace Pane, UVs (Right):\n- Hold SHIFT and use the mouse wheel or arrows to modify in increments of 0.1\n- Hold CTRL and use the mouse wheel or arrows to modify in single texture pixels\n\nFace Pane, Textures (Right):\n- Copy, then hold SHIFT and click Paste to assign a texture to all faces of a cube\n- Copy, then hold CTRL+SHIFT and click Paste to assign a texture to all faces and child elements\n- Hold SHIFT and toggle Enabled, Auto Resolution or Snap UV to toggle all faces\n\nFace Pane, Properties (Right):\n- Hold CTRL+SHIFT and select a wind mode to apply it to the entire element\n\nKeyframe Pane, Right:\n- Hold SHIFT and toggle Position, Rotation or Stretch to avoid creating a tweening keyframe",
			"dialog.credits.title" to "Credits",
			"dialog.credits.heading" to "Vintage Story Model Creator",
			"dialog.credits.subheading" to "Based on MrCrayfish's Model Creator for Minecraft",
			"dialog.credits.body" to "All praise for this program should go to MrCrayFish for making this awesome and simply to use tool originally for Minecraft. He open sourced it and so Tyron took the freedom to adjust it to his needs for Vintage Story. If you like this program, show some love to MrCrayFish! <3\n\nSome of the features added by Tyron:\n- Animations and keyframe editor, GIF animation exporter\n- Undo/redo capability\n- More streamlined loading and saving system\n- Drag&drop loading of models and textures\n- Texture autoreload\n- Entity Texture mode with box-uv-auto-unwrap\n- UV Map exporter\n- Attachment point editor",
			"dialog.credits.donate" to "Donate",
			"dialog.credits.twitter" to "Twitter",
			"dialog.credits.facebook" to "Facebook",
			"dialog.close" to "Close",
			"dialog.save" to "Save",
			"dialog.apply" to "Apply",
			"dialog.cancel" to "Cancel",
			"dialog.duplicate" to "Duplicate",
			"dialog.removeStepParent" to "Remove step parent",
			"dialog.elementTreeHeight.title" to "Element Tree height",
			"dialog.elementTreeHeight.label" to "Element Tree Height",
			"dialog.frameSelection.title" to "Duplicate to Target Frame",
			"dialog.frameSelection.label" to "For Target frame",
			"dialog.frameSelection.negative" to "Must be a positive frame number",
			"dialog.frameSelection.exists" to "Can't duplicate to this frame, there is already a key frame at this position. Delete that one first.",
			"dialog.resize.title" to "Resize Element",
			"dialog.resize.label" to "Size Multiplier",
			"dialog.resize.note" to "Will be applied to the selected element tree",
			"dialog.resize.scaleUv" to "Scale UV",
			"dialog.resize.scaleUv.tooltip" to "If off, it will not rescale the UV, but will cause wonky behavior if UVs are moved",
			"dialog.stepParent.title" to "Select step parent element",
			"dialog.stepParent.label" to "Element",
			"dialog.stepParent.tooltip" to "To define a parent element, without actually having it be part of the model. Useful for defining child elements of backdrop models.",
			"dialog.textureSize.title" to "Texture Size",
			"dialog.textureSize.row1" to "Texture Pack Resolution",
			"dialog.textureSize.row2" to "(= amount of pixels per voxel)",
			"dialog.textureSize.row3" to "(only used during UV map export)",
			"dialog.textureSize.width" to "Width",
			"dialog.textureSize.height" to "Height",
			"dialog.textureSize.multipleOfEight" to "Width and Height, multiplied with the scale, must be a multiple of 8!",
			"dialog.textureSize.invalidValues" to "Invalid values",
			"dialog.imgurClientId.title" to "Imgur Client ID",
			"dialog.imgurClientId.label" to "Client ID",
			"dialog.imgurClientId.note" to "Create an Imgur application and paste its client id here to enable screenshot uploads.",
			"dialog.imgurClientId.save" to "Save",
			"dialog.textureChooser.title" to "Select Texture",
			"dialog.animationSelector.title" to "Select Animation",
			"filePicker.openJson" to "Select file to open",
			"filePicker.importJson" to "Select file to import",
			"filePicker.openBackdrop" to "Select file to import as backdrop",
			"filePicker.openMountBackdrop" to "Select file to import as mount backdrop",
			"filePicker.texturePath" to "Texture Path",
			"filePicker.shapePath" to "Shape Path",
			"filePicker.colorPath" to "Color Path",
			"filePicker.outputUvMap" to "Output Directory",
			"filePicker.saveScreenshot" to "Output Directory",
			"filePicker.saveGif" to "Save gif file to...",
			"filePicker.savePng" to "Save png files to...",
			"filePicker.saveJson" to "Save JSON",
			"filePicker.exportUvMap" to "Export",
			"filePicker.save" to "Save",
			"status.saveFailed" to "Could not save the document.",
			"status.openFailed" to "Could not open the document.",
			"status.importFailed" to "Could not import the document.",
			"status.saved" to "Saved {0}.",
			"status.opened" to "Opened {0}.",
			"status.triangleCount" to "Amount of triangles: {0}",
			"status.uploadSucceeded" to "{0} has been copied to your clipboard.",
			"status.uploadFailed" to "Failed to upload screenshot. Check your internet connection then try again.",
			"status.uploadSuccessTitle" to "Success",
			"status.uploadErrorTitle" to "Error",
			"status.noFilePicker" to "No file picker is connected to this shell.",
			"status.operationNotAvailable" to "This action is not wired yet.",
			"status.reloadedTextures" to "Textures reloaded.",
			"status.screenshotSaved" to "Screenshot saved to {0}.",
			"status.snowTextureRequested" to "Snow layer requested, but snowcover.png is not available.",
			"status.uvMapExported" to "UV map exported to {0}.",
			"status.animationExported" to "Animation exported to {0}.",
			"status.documentUnsaved" to "You have not saved your changes yet, would you like to save now?",
			"status.warning" to "Warning",
			"status.crashTitle" to "Crash!",
			"status.crashBody" to "Program crashed, please report this error. Exception: {0}",
			"status.mainLoopCrashBody" to "Main loop crashed, please report this error. Exception: {0}",
			"viewport.unavailable" to "Viewport unavailable: no OpenGL context could be created.",
			"keyframes.animation" to "Animation",
			"keyframes.addRemove" to "Add/Remove",
			"keyframes.mountAnimations" to "Mount Animations",
			"keyframes.backdropAnimations" to "Backdrop Animations",
			"keyframes.duration" to "Duration in Frames",
			"keyframes.shortenWarning" to "Key frames above frame {0} will be deleted. Proceed?",
			"keyframes.proceed" to "Proceed",
			"keyframes.frameIndicator" to "{0} / {1}",
			"keyframes.play" to "Play",
			"keyframes.pause" to "Pause",
			"keyframes.previous" to "Prev",
			"keyframes.next" to "Next",
			"keyframes.keyFrames" to "Key Frames",
			"keyframes.frameNumber" to "#",
			"keyframes.positionFlag" to "P",
			"keyframes.rotationFlag" to "R",
			"keyframes.stretchFlag" to "S",
			"keyframes.empty" to "No key frames",
			"keyframes.delete" to "Delete",
			"keyframes.duplicate" to "Duplicate",
			"keyframes.moveLeft" to "Left",
			"keyframes.moveRight" to "Right",
			"keyframes.treadmill" to "Treadmill",
			"keyframes.treadmillSpeed" to "Treadmill Speed",
			"keyframes.noSelection" to "Select an animation and element",
			"keyframes.noKeyFrame" to "No key frame at this frame",
			"keyframes.position" to "Position",
			"keyframes.rotation" to "Rotation",
			"keyframes.stretch" to "Stretch",
			"keyframes.xyzRotation" to "XYZ Rotation",
			"keyframes.shortestRotationX" to "Shortest rotation X",
			"keyframes.shortestRotationY" to "Shortest rotation Y",
			"keyframes.shortestRotationZ" to "Shortest rotation Z",
			"keyframes.increase" to "+",
			"keyframes.decrease" to "-",
			"keyframes.axisX" to "X",
			"keyframes.axisY" to "Y",
			"keyframes.axisZ" to "Z",
			"animations.empty" to "No animations",
			"animations.new" to "New",
			"animations.delete" to "Delete",
			"animations.deleteConfirm" to "Really delete this Animation?",
			"animations.confirmDelete" to "Delete",
			"animations.cancel" to "Cancel",
			"animations.name" to "Name",
			"animations.code" to "Code",
			"animations.version" to "Version",
			"animations.versionZero" to "0",
			"animations.versionOne" to "1",
			"animations.onActivityStopped" to "On Activity stopped",
			"animations.onAnimationEnd" to "On Animation ended",
			"animations.duplicateName" to "An animation with this name already exists.",
			"uv.noTexture" to "No texture",
			"uv.empty" to "No UV rectangles to show",
			"attachment.points.title" to "Attachment Points",
			"attachment.points.noElement" to "No element selected.",
			"attachment.points.empty" to "No attachment points.",
			"attachment.points.add" to "Add",
			"attachment.points.remove" to "Remove",
			"attachment.points.code" to "Code",
			"attachment.points.codeInUse" to "This attachment point code is already in use.",
			"attachment.position.title" to "Position",
			"attachment.rotation.title" to "XYZ Rotation",
			"attachment.axis.x" to "X",
			"attachment.axis.y" to "Y",
			"attachment.axis.z" to "Z",
			"attachment.position.increaseAxis" to "+{0}",
			"attachment.position.decreaseAxis" to "-{0}",
			"attachment.step.increase" to "+",
			"attachment.step.decrease" to "-",
			"texture.chooser.texturesTitle" to "Textures",
			"texture.chooser.missingTitle" to "Missing Textures",
			"texture.chooser.noTextures" to "No textures in this document.",
			"texture.chooser.selectPrompt" to "Select a texture from the list.",
			"texture.chooser.noPath" to "No path",
			"texture.chooser.missingPath" to "Missing: {0}",
			"texture.chooser.missingLabel" to "Missing",
			"texture.chooser.previewUnavailable" to "No preview",
			"texture.chooser.pixelSize" to "{0} x {1} px",
			"texture.chooser.voxelSize" to "{0} x {1} voxels",
			"texture.chooser.codeLabel" to "Texture Code",
			"texture.chooser.codeEmpty" to "Texture code cannot be empty.",
			"texture.chooser.codeInUse" to "This texture code is already in use.",
			"texture.chooser.selectedSizeTitle" to "Selected Texture Size",
			"texture.chooser.defaultSizeTitle" to "Default Texture Size",
			"texture.chooser.applySelectedSize" to "Apply Texture Size",
			"texture.chooser.applyDefaultSize" to "Apply Default Size",
			"texture.chooser.importLabel" to "Import...",
			"texture.chooser.importTitle" to "Select PNG image to load",
			"texture.chooser.importReadFailed" to "Could not read the selected texture file.",
			"texture.chooser.importInvalidPng" to "Could not load this texture, is this a valid png file?",
			"texture.chooser.importInvalidSize" to "Cannot load this texture, the width or length is not a multiple of 8 ({0}x{1})",
			"tree.add" to "Add",
			"tree.remove" to "Remove",
			"tree.duplicate" to "Duplicate",
			"tree.empty" to "No elements",
			"element.section.size" to "Voxel Size",
			"element.section.position" to "Position",
			"element.section.origin" to "Origin",
			"element.section.rotation" to "XYZ Rotation",
			"element.section.properties" to "Element Properties",
			"element.size.width" to "Width",
			"element.size.height" to "Height",
			"element.size.depth" to "Depth",
			"element.axis.x" to "X",
			"element.axis.y" to "Y",
			"element.axis.z" to "Z",
			"element.rotation.rescale" to "Rescale",
			"element.properties.shade" to "Shade",
			"element.properties.gradientShade" to "Gradient shade",
			"element.properties.renderInEditor" to "Render in editor",
			"element.properties.climateColorMap" to "Climate color map",
			"element.properties.seasonColorMap" to "Season color map",
			"element.properties.renderPass" to "Render pass",
			"element.properties.zOffset" to "Z-Offset",
			"element.properties.stepParent" to "Step parent element",
			"element.properties.stepParentUnset" to "Not set",
			"element.renderPass.default" to "Default",
			"element.renderPass.opaque" to "Opaque",
			"element.renderPass.opaqueNoCull" to "OpaqueNoCull",
			"element.renderPass.blendNoCull" to "BlendNoCull",
			"element.renderPass.transparent" to "Transparent",
			"element.renderPass.liquid" to "Liquid",
			"element.renderPass.topSoil" to "TopSoil",
			"element.renderPass.meta" to "Meta",
			"face.section.side" to "Side",
			"face.section.uv" to "Face UV",
			"face.section.texture" to "Texture",
			"face.section.properties" to "Properties",
			"face.section.elementUv" to "Element UV",
			"face.section.rotation" to "Rotation",
			"face.side.north" to "North",
			"face.side.east" to "East",
			"face.side.south" to "South",
			"face.side.west" to "West",
			"face.side.up" to "Up",
			"face.side.down" to "Down",
			"face.uv.startU" to "U start",
			"face.uv.startV" to "V start",
			"face.uv.endU" to "U end",
			"face.uv.endV" to "V end",
			"face.uv.autoUV" to "Auto resolution",
			"face.uv.snapUV" to "Snap UV",
			"face.rotation.label" to "{0}\u00b0",
			"face.texture.code" to "Texture code",
			"face.texture.clear" to "Clear",
			"face.texture.copy" to "Copy",
			"face.texture.paste" to "Paste",
			"face.texture.none" to "(none)",
			"face.texture.empty" to "No textures in document",
			"face.texture.missing" to "Missing",
			"face.properties.enabled" to "Enabled",
			"face.properties.cullface" to "Cull face",
			"face.properties.frostable" to "Frostable",
			"face.properties.glow" to "Glow Level (0..255)",
			"face.properties.reflectiveMode" to "Reflective Mode",
			"face.properties.windMode" to "Wind mode {0}",
			"face.properties.windData" to "Wind Data",
			"face.reflective.notReflective" to "Not reflective",
			"face.reflective.weaklyRandom" to "Weakly random reflective",
			"face.reflective.weakly" to "Weakly reflective",
			"face.reflective.strongly" to "Strongly reflective",
			"face.wind.default" to "Default",
			"face.wind.noWind" to "NoWind",
			"face.wind.weakWind" to "WeakWind",
			"face.wind.normalWind" to "NormalWind",
			"face.wind.leaves" to "Leaves",
			"face.wind.bend" to "Bend",
			"face.wind.tallBend" to "Tallbend",
			"face.wind.water" to "Water",
			"face.wind.extraWeakWind" to "ExtraWeakWind",
			"face.wind.fruit" to "Fruit",
			"face.wind.weakWindNoBend" to "WeakWindNoBend",
			"face.wind.inverseBend" to "Inverse Bend (Vines)",
			"face.wind.waterplant" to "Waterplant (Seaweed)",
			"face.wind.followWaterWaves" to "Follow Water waves",
			"face.wind.weakReducedAlpha" to "Weak wind + reduced alphatest",
			"face.elementUv.autoUnwrap" to "Auto-Unwrap",
			"face.elementUv.alternateUnwrap" to "Alternate unwrap direction",
			"face.elementUv.positionTitle" to "UV Position (all Faces)",
			"face.elementUv.unwrapOrder" to "UV Unwrap Order",
			"face.unwrap.compact" to "Compact",
			"face.unwrap.northFront" to "North is front",
			"face.unwrap.eastFront" to "East is front",
			"face.unwrap.southFront" to "South is front",
			"face.unwrap.westFront" to "West is front",
			"face.unwrap.upFront" to "Up is front",
			"face.unwrap.downFront" to "Down is front",
			"face.unwrap.upFrontSaraty" to "Up is front (Saratymode)",
			"face.unwrap.sideFront" to "{0} is front",
			"face.unwrap.sideFrontSaraty" to "{0} is front (Saratymode)",
			"keyframes.mountAnimationFrame" to "Mount Animation ({0})",
			"dialog.confirmExit.title" to "Unsaved changes",
			"dialog.confirmExit.message" to "You have unsaved changes. Discard them and exit?",
			"dialog.confirmExit.discard" to "Discard",
			"status.colorConfigLoaded" to "Color config reloaded.",
			"status.colorConfigNotFound" to "Color Config not found",
			"status.colorConfigFailed" to "Could not load the color config.",
			"menu.settings" to "Settings...",
			"menu.settings.tooltip" to "Open preferences",
			"menu.commandPalette" to "Command Palette...",
			"menu.commandPalette.tooltip" to "Search and run any command",
			"palette.placeholder" to "Type a command...",
			"palette.empty" to "No matching commands",
			"status.contextHint" to "Ctrl+Shift+P: command palette",
			"status.noSelection" to "No selection",
			"status.selectedElement" to "{0}",
			"status.selectedElementFace" to "{0} · {1}",
			"status.elements" to "{0} elements",
			"status.triangles" to "{0} triangles",
			"status.frame" to "Frame {0}",
			"status.frameOf" to "Frame {0}/{1}",
			"settings.title" to "Settings",
			"settings.close" to "Close settings",
			"settings.category.interface" to "Interface",
			"settings.category.paths" to "Paths",
			"settings.category.keybindings" to "Input",
			"settings.category.imgur" to "Imgur",
			"settings.interface.windPreview" to "Wind preview",
			"settings.interface.elementTreeHeight" to "Element tree height",
			"settings.interface.noTextureScale" to "No-texture scale",
			"settings.paths.texture" to "Texture base path",
			"settings.paths.textureHint" to "Base directory for document texture sub-paths.",
			"settings.paths.shape" to "Shape base path",
			"settings.paths.shapeHint" to "Base directory for backdrop shape files.",
			"settings.paths.color" to "Color config path",
			"settings.paths.colorHint" to "Optional element color configuration file.",
			"settings.keybindings.title" to "Keybindings",
			"settings.keybindings.note" to "Read-only view of the shortcuts bound in the shared keymap.",
			"settings.keybindings.unbound" to "Unbound",
			"settings.imgur.clientId" to "Imgur client ID",
			"settings.imgur.hint" to "Used for screenshot uploads. Leave empty to disable.",
			"keybinding.moveUp" to "Move selected element up",
			"keybinding.moveForward" to "Move selected element forward",
			"keybinding.moveRight" to "Move selected element right",
			"keybinding.moveBackward" to "Move selected element backward",
			"keybinding.moveLeft" to "Move selected element left",
			"keybinding.moveDown" to "Move selected element down",
			"workspace.modelling" to "Modelling",
			"workspace.texturing" to "Texturing",
			"workspace.animation" to "Animation",
			"workspace.new" to "New Workspace",
			"workspace.newName" to "Workspace",
			"workspace.copySuffix" to "Copy",
			"workspace.rename" to "Rename",
			"workspace.duplicate" to "Duplicate",
			"workspace.delete" to "Delete",
			"workspace.reset" to "Reset to Default",
			"workspace.area.splitHorizontal" to "Split Left/Right",
			"workspace.area.splitVertical" to "Split Top/Bottom",
			"workspace.area.close" to "Close Area",
			"workspace.area.changeSpace" to "Change Space",
			"workspace.space.viewport" to "Viewport",
			"workspace.space.elementTree" to "Element Tree",
			"workspace.space.elementInspector" to "Element Inspector",
			"workspace.space.faceInspector" to "Face Inspector",
			"workspace.space.keyframes" to "Keyframes",
			"workspace.space.keyframeChannels" to "Keyframe Channels",
			"workspace.space.attachmentPoints" to "Attachment Points",
			"workspace.space.uvEditor" to "UV Editor",
			"workspace.space.textures" to "Textures",
			"tree.addGroup" to "New Group",
			"tree.addCube" to "New Cube",
			"tree.expandAll" to "Expand All",
			"tree.collapseAll" to "Collapse All",
			"tree.filterPlaceholder" to "Filter layers...",
			"tree.clearFilter" to "Clear filter",
			"tree.rename" to "Rename",
			"tree.ungroup" to "Ungroup",
			"tree.deleteGroup" to "Delete Group",
			"tree.deleteGroupContents" to "Delete Group and Contents",
			"tree.newGroupHere" to "New Group Inside",
			"tree.newCubeInside" to "New Cube Inside",
			"tree.groupSelected" to "Group Selected",
			"tree.rootDrop" to "Drop here to move to root",
			"tree.toggleVisibility" to "Toggle visibility",
			"tooltip.treeAddGroup" to "New Group",
			"tooltip.treeAddCube" to "New Cube",
			"tooltip.treeExpandAll" to "Expand All",
			"tooltip.treeCollapseAll" to "Collapse All",
		)

	/** The catalogs shipped per language tag; English is the baseline and the only current catalog. */
	private val catalogsByLanguage: Map<String, Map<String, String>> =
		mapOf(FALLBACK_LOCALE_TAG to catalog)

	/**
	 * Returns the string catalog for [languageTag], matching regional tags to their language catalog and
	 * falling back to English when no shipped catalog matches.
	 *
	 * @param String languageTag The BCP-47 UI language tag.
	 * @return Map<String, String> The catalog for the matched language.
	 */
	internal fun catalogFor(languageTag: String): Map<String, String> {
		val matchedLanguage = matchUiLanguage(listOf(languageTag), catalogsByLanguage.keys)

		return catalogsByLanguage[matchedLanguage] ?: catalog
	}

	/**
	 * Reads one catalog entry for [languageTag] without placeholder substitution.
	 *
	 * @param String key The catalog key.
	 * @param String languageTag The BCP-47 UI language tag.
	 * @return String The catalog text.
	 */
	fun text(key: String, languageTag: String = FALLBACK_LOCALE_TAG): String = catalogFor(languageTag).getValue(key)

	/**
	 * Reads one catalog entry for the composition's active [LocalAppLocale].
	 *
	 * @param String key The catalog key.
	 * @return String The catalog text for the active UI language.
	 */
	@Composable
	fun localized(key: String): String = text(key, LocalAppLocale.current)

	/** The application title shown in the window chrome. */
	val appTitle: String = catalog.getValue("app.title")

	/** The placeholder document name shown before a file is saved or opened. */
	val untitled: String = catalog.getValue("app.untitled")

	/** The File menu title. */
	val menuFile: String = catalog.getValue("menu.file")

	/** The Edit menu title. */
	val menuEdit: String = catalog.getValue("menu.edit")

	/** The View menu title. */
	val menuView: String = catalog.getValue("menu.view")

	/** The Project menu title. */
	val menuProject: String = catalog.getValue("menu.project")

	/** The Tools menu title. */
	val menuTools: String = catalog.getValue("menu.tools")

	/** The Export menu title. */
	val menuExport: String = catalog.getValue("menu.export")

	/** The Controls and Credits menu title. */
	val menuHelp: String = catalog.getValue("menu.help")

	/** The indicator shown on a collapsed submenu row. */
	val menuSubmenuCollapsed: String = catalog.getValue("menu.submenu.collapsed")

	/** The indicator shown on an expanded submenu row. */
	val menuSubmenuExpanded: String = catalog.getValue("menu.submenu.expanded")

	/** The New menu item. */
	val menuNew: String = catalog.getValue("menu.new")

	/** The New menu item tooltip. */
	val menuNewTooltip: String = catalog.getValue("menu.new.tooltip")

	/** The Open menu item. */
	val menuOpen: String = catalog.getValue("menu.open")

	/** The Open menu item tooltip. */
	val menuOpenTooltip: String = catalog.getValue("menu.open.tooltip")

	/** The Import menu item. */
	val menuImport: String = catalog.getValue("menu.import")

	/** The Import menu item tooltip. */
	val menuImportTooltip: String = catalog.getValue("menu.import.tooltip")

	/** The Save menu item. */
	val menuSave: String = catalog.getValue("menu.save")

	/** The Save menu item tooltip. */
	val menuSaveTooltip: String = catalog.getValue("menu.save.tooltip")

	/** The Save As menu item. */
	val menuSaveAs: String = catalog.getValue("menu.saveAs")

	/** The Save As menu item tooltip. */
	val menuSaveAsTooltip: String = catalog.getValue("menu.saveAs.tooltip")

	/** The texture base path menu item. */
	val menuTexturePath: String = catalog.getValue("menu.texturePath")

	/** The texture base path menu item tooltip. */
	val menuTexturePathTooltip: String = catalog.getValue("menu.texturePath.tooltip")

	/** The shape base path menu item. */
	val menuShapePath: String = catalog.getValue("menu.shapePath")

	/** The shape base path menu item tooltip. */
	val menuShapePathTooltip: String = catalog.getValue("menu.shapePath.tooltip")

	/** The color config path menu item. */
	val menuColorPath: String = catalog.getValue("menu.colorPath")

	/** The color config path menu item tooltip. */
	val menuColorPathTooltip: String = catalog.getValue("menu.colorPath.tooltip")

	/** The Exit menu item. */
	val menuExit: String = catalog.getValue("menu.exit")

	/** The Exit menu item tooltip. */
	val menuExitTooltip: String = catalog.getValue("menu.exit.tooltip")

	/** The Undo menu item. */
	val menuUndo: String = catalog.getValue("menu.undo")

	/** The Undo menu item tooltip. */
	val menuUndoTooltip: String = catalog.getValue("menu.undo.tooltip")

	/** The Redo menu item. */
	val menuRedo: String = catalog.getValue("menu.redo")

	/** The Redo menu item tooltip. */
	val menuRedoTooltip: String = catalog.getValue("menu.redo.tooltip")

	/** The Add cube menu item. */
	val menuAddCube: String = catalog.getValue("menu.addCube")

	/** The Add cube menu item tooltip. */
	val menuAddCubeTooltip: String = catalog.getValue("menu.addCube.tooltip")

	/** The Add face menu item. */
	val menuAddFace: String = catalog.getValue("menu.addFace")

	/** The Add face menu item tooltip. */
	val menuAddFaceTooltip: String = catalog.getValue("menu.addFace.tooltip")

	/** The keep-reparented-elements checkbox label. */
	val menuRepositionWhenReparented: String = catalog.getValue("menu.repositionWhenReparented")

	/** The keep-reparented-elements checkbox tooltip. */
	val menuRepositionWhenReparentedTooltip: String = catalog.getValue("menu.repositionWhenReparented.tooltip")

	/** The Show Grid and Compass checkbox label. */
	val menuShowGrid: String = catalog.getValue("menu.showGrid")

	/** The Show Grid and Compass tooltip. */
	val menuShowGridTooltip: String = catalog.getValue("menu.showGrid.tooltip")

	/** The UV element names checkbox label. */
	val menuUvShowNames: String = catalog.getValue("menu.uvShowNames")

	/** The UV element names checkbox tooltip. */
	val menuUvShowNamesTooltip: String = catalog.getValue("menu.uvShowNames.tooltip")

	/** The Show element shade checkbox label. */
	val menuShowShade: String = catalog.getValue("menu.showShade")

	/** The Show element shade tooltip. */
	val menuShowShadeTooltip: String = catalog.getValue("menu.showShade.tooltip")

	/** The Render Textures checkbox label. */
	val menuRenderTextures: String = catalog.getValue("menu.renderTextures")

	/** The Render Textures checkbox tooltip. */
	val menuRenderTexturesTooltip: String = catalog.getValue("menu.renderTextures.tooltip")

	/** The Render Texture Transparency checkbox label. */
	val menuRenderTransparency: String = catalog.getValue("menu.renderTransparency")

	/** The Render Texture Transparency tooltip. */
	val menuRenderTransparencyTooltip: String = catalog.getValue("menu.renderTransparency.tooltip")

	/** The Dark Mode checkbox label. */
	val menuDarkMode: String = catalog.getValue("menu.darkMode")

	/** The Dark Mode checkbox tooltip. */
	val menuDarkModeTooltip: String = catalog.getValue("menu.darkMode.tooltip")

	/** The Element tree height menu item. */
	val menuElementTreeHeight: String = catalog.getValue("menu.elementTreeHeight")

	/** The Element tree height menu item tooltip. */
	val menuElementTreeHeightTooltip: String = catalog.getValue("menu.elementTreeHeight.tooltip")

	/** The Wind preview submenu title. */
	val menuWindPreview: String = catalog.getValue("menu.windPreview")

	/** The Wind preview submenu tooltip. */
	val menuWindPreviewTooltip: String = catalog.getValue("menu.windPreview.tooltip")

	/** The wind preview Off entry. */
	val menuWindOff: String = catalog.getValue("menu.windOff")

	/** The wind preview selected-element entry. */
	val menuWindSelected: String = catalog.getValue("menu.windSelected")

	/** The wind preview all-elements entry. */
	val menuWindAll: String = catalog.getValue("menu.windAll")

	/** The Unlock all Angles checkbox label. */
	val menuUnlockAngles: String = catalog.getValue("menu.unlockAngles")

	/** The Unlock all Angles checkbox tooltip. */
	val menuUnlockAnglesTooltip: String = catalog.getValue("menu.unlockAngles.tooltip")

	/** The Entity Texturing Mode checkbox label. */
	val menuEntityTextureMode: String = catalog.getValue("menu.entityTextureMode")

	/** The Entity Texturing Mode checkbox tooltip. */
	val menuEntityTextureModeTooltip: String = catalog.getValue("menu.entityTextureMode.tooltip")

	/** The Texture Size menu item. */
	val menuTextureSize: String = catalog.getValue("menu.textureSize")

	/** The Texture Size menu item tooltip. */
	val menuTextureSizeTooltip: String = catalog.getValue("menu.textureSize.tooltip")

	/** The Round UV Mode checkbox label. */
	val menuRoundUvMode: String = catalog.getValue("menu.roundUvMode")

	/** The Round UV Mode checkbox tooltip. */
	val menuRoundUvModeTooltip: String = catalog.getValue("menu.roundUvMode.tooltip")

	/** The Saraty Mode checkbox label. */
	val menuSaratyMode: String = catalog.getValue("menu.saratyMode")

	/** The Saraty Mode checkbox tooltip. */
	val menuSaratyModeTooltip: String = catalog.getValue("menu.saratyMode.tooltip")

	/** The Save disabled faces checkbox label. */
	val menuSaveDisabledFaces: String = catalog.getValue("menu.saveDisabledFaces")

	/** The Save disabled faces checkbox tooltip. */
	val menuSaveDisabledFacesTooltip: String = catalog.getValue("menu.saveDisabledFaces.tooltip")

	/** The Autoreload changed textures checkbox label. */
	val menuAutoreloadTextures: String = catalog.getValue("menu.autoreloadTextures")

	/** The Autoreload changed textures checkbox tooltip. */
	val menuAutoreloadTexturesTooltip: String = catalog.getValue("menu.autoreloadTextures.tooltip")

	/** The Reload textures now menu item. */
	val menuReloadTextures: String = catalog.getValue("menu.reloadTextures")

	/** The Reload textures now menu item tooltip. */
	val menuReloadTexturesTooltip: String = catalog.getValue("menu.reloadTextures.tooltip")

	/** The Set backdrop menu item. */
	val menuSetBackdrop: String = catalog.getValue("menu.setBackdrop")

	/** The Set backdrop menu item tooltip. */
	val menuSetBackdropTooltip: String = catalog.getValue("menu.setBackdrop.tooltip")

	/** The Clear backdrop menu item. */
	val menuClearBackdrop: String = catalog.getValue("menu.clearBackdrop")

	/** The Clear backdrop menu item tooltip. */
	val menuClearBackdropTooltip: String = catalog.getValue("menu.clearBackdrop.tooltip")

	/** The Set mount backdrop menu item. */
	val menuSetMountBackdrop: String = catalog.getValue("menu.setMountBackdrop")

	/** The Set mount backdrop menu item tooltip. */
	val menuSetMountBackdropTooltip: String = catalog.getValue("menu.setMountBackdrop.tooltip")

	/** The Clear mount backdrop menu item. */
	val menuClearMountBackdrop: String = catalog.getValue("menu.clearMountBackdrop")

	/** The Clear mount backdrop menu item tooltip. */
	val menuClearMountBackdropTooltip: String = catalog.getValue("menu.clearMountBackdrop.tooltip")

	/** The Resize Element menu item. */
	val menuResizeElement: String = catalog.getValue("menu.resizeElement")

	/** The Resize Element menu item tooltip. */
	val menuResizeElementTooltip: String = catalog.getValue("menu.resizeElement.tooltip")

	/** The Randomize Texture submenu title. */
	val menuRandomizeTexture: String = catalog.getValue("menu.randomizeTexture")

	/** The Randomize Texture submenu tooltip. */
	val menuRandomizeTextureTooltip: String = catalog.getValue("menu.randomizeTexture.tooltip")

	/** The Randomize selected element entry. */
	val menuRandomizeSelected: String = catalog.getValue("menu.randomizeSelected")

	/** The Randomize selected element tooltip. */
	val menuRandomizeSelectedTooltip: String = catalog.getValue("menu.randomizeSelected.tooltip")

	/** The Randomize selected element and children entry. */
	val menuRandomizeSelectedChildren: String = catalog.getValue("menu.randomizeSelectedChildren")

	/** The Randomize selected element and children tooltip. */
	val menuRandomizeSelectedChildrenTooltip: String = catalog.getValue("menu.randomizeSelectedChildren.tooltip")

	/** The Randomize all elements entry. */
	val menuRandomizeAll: String = catalog.getValue("menu.randomizeAll")

	/** The Randomize all elements tooltip. */
	val menuRandomizeAllTooltip: String = catalog.getValue("menu.randomizeAll.tooltip")

	/** The Delete unused textures menu item. */
	val menuDeleteUnusedTextures: String = catalog.getValue("menu.deleteUnusedTextures")

	/** The Delete unused textures tooltip. */
	val menuDeleteUnusedTexturesTooltip: String = catalog.getValue("menu.deleteUnusedTextures.tooltip")

	/** The Generate Snow Layer menu item. */
	val menuGenerateSnowLayer: String = catalog.getValue("menu.generateSnowLayer")

	/** The Generate Snow Layer tooltip. */
	val menuGenerateSnowLayerTooltip: String = catalog.getValue("menu.generateSnowLayer.tooltip")

	/** The Unwrap all UVs menu item. */
	val menuUnwrapAllUvs: String = catalog.getValue("menu.unwrapAllUvs")

	/** The Unwrap all UVs tooltip. */
	val menuUnwrapAllUvsTooltip: String = catalog.getValue("menu.unwrapAllUvs.tooltip")

	/** The Reload Color Config menu item. */
	val menuReloadColorConfig: String = catalog.getValue("menu.reloadColorConfig")

	/** The Reload Color Config tooltip. */
	val menuReloadColorConfigTooltip: String = catalog.getValue("menu.reloadColorConfig.tooltip")

	/** The Reduce decimals menu item. */
	val menuReduceDecimals: String = catalog.getValue("menu.reduceDecimals")

	/** The Reduce decimals tooltip. */
	val menuReduceDecimalsTooltip: String = catalog.getValue("menu.reduceDecimals.tooltip")

	/** The Rotate 90 degrees submenu title. */
	val menuRotate90: String = catalog.getValue("menu.rotate90")

	/** The Rotate 90 degrees submenu tooltip. */
	val menuRotate90Tooltip: String = catalog.getValue("menu.rotate90.tooltip")

	/** The Rotate clockwise entry. */
	val menuRotateClockwise: String = catalog.getValue("menu.rotateClockwise")

	/** The Rotate anti-clockwise entry. */
	val menuRotateAntiClockwise: String = catalog.getValue("menu.rotateAntiClockwise")

	/** The Auto-Guess Wind mode submenu title. */
	val menuAutoWind: String = catalog.getValue("menu.autoWind")

	/** The Auto-Guess Wind mode submenu tooltip. */
	val menuAutoWindTooltip: String = catalog.getValue("menu.autoWind.tooltip")

	/** The normal wind entry. */
	val menuAutoWindNormal: String = catalog.getValue("menu.autoWindNormal")

	/** The weak wind entry. */
	val menuAutoWindWeak: String = catalog.getValue("menu.autoWindWeak")

	/** The bend wind entry. */
	val menuAutoWindBend: String = catalog.getValue("menu.autoWindBend")

	/** The tall bend entry. */
	val menuAutoWindTallBend: String = catalog.getValue("menu.autoWindTallBend")

	/** The weak-wind no-bend entry. */
	val menuAutoWindWeakNoBend: String = catalog.getValue("menu.autoWindWeakNoBend")

	/** The weak-wind bend entry. */
	val menuAutoWindWeakBend: String = catalog.getValue("menu.autoWindWeakBend")

	/** The all-wind-off entry. */
	val menuAutoWindAllOff: String = catalog.getValue("menu.autoWindAllOff")

	/** The extra-weak wind entry. */
	val menuAutoWindExtraWeak: String = catalog.getValue("menu.autoWindExtraWeak")

	/** The Count triangles menu item. */
	val menuCountTriangles: String = catalog.getValue("menu.countTriangles")

	/** The Count triangles tooltip. */
	val menuCountTrianglesTooltip: String = catalog.getValue("menu.countTriangles.tooltip")

	/** The Autogenerate animation codes menu item. */
	val menuAutoAnimationCodes: String = catalog.getValue("menu.autoAnimationCodes")

	/** The Autogenerate animation codes tooltip. */
	val menuAutoAnimationCodesTooltip: String = catalog.getValue("menu.autoAnimationCodes.tooltip")

	/** The Export UV Map menu item. */
	val menuExportUvMap: String = catalog.getValue("menu.exportUvMap")

	/** The Export UV Map tooltip. */
	val menuExportUvMapTooltip: String = catalog.getValue("menu.exportUvMap.tooltip")

	/** The Save Screenshot menu item. */
	val menuSaveScreenshot: String = catalog.getValue("menu.saveScreenshot")

	/** The Save Screenshot tooltip. */
	val menuSaveScreenshotTooltip: String = catalog.getValue("menu.saveScreenshot.tooltip")

	/** The Imgur link menu item. */
	val menuImgurLink: String = catalog.getValue("menu.imgurLink")

	/** The Imgur link tooltip. */
	val menuImgurLinkTooltip: String = catalog.getValue("menu.imgurLink.tooltip")

	/** The Imgur client id menu item. */
	val menuImgurClientId: String = catalog.getValue("menu.imgurClientId")

	/** The Imgur client id tooltip. */
	val menuImgurClientIdTooltip: String = catalog.getValue("menu.imgurClientId.tooltip")

	/** The GIF animation export menu item. */
	val menuExportGif: String = catalog.getValue("menu.exportGif")

	/** The GIF animation export tooltip. */
	val menuExportGifTooltip: String = catalog.getValue("menu.exportGif.tooltip")

	/** The PNG animation export menu item. */
	val menuExportPng: String = catalog.getValue("menu.exportPng")

	/** The PNG animation export tooltip. */
	val menuExportPngTooltip: String = catalog.getValue("menu.exportPng.tooltip")

	/** The Controls menu item. */
	val menuControls: String = catalog.getValue("menu.controls")

	/** The Controls tooltip. */
	val menuControlsTooltip: String = catalog.getValue("menu.controls.tooltip")

	/** The Credits menu item. */
	val menuCredits: String = catalog.getValue("menu.credits")

	/** The Credits tooltip. */
	val menuCreditsTooltip: String = catalog.getValue("menu.credits.tooltip")

	/** The left keyframe panel heading. */
	val panelLeftKeyframes: String = catalog.getValue("panel.leftKeyframes")

	/** The UV editor panel heading. */
	val panelUvEditor: String = catalog.getValue("panel.uvEditor")

	/** The element tree panel heading. */
	val panelElementTree: String = catalog.getValue("panel.elementTree")

	/** The Cube tab label. */
	val panelCubeTab: String = catalog.getValue("panel.cubeTab")

	/** The Face tab label. */
	val panelFaceTab: String = catalog.getValue("panel.faceTab")

	/** The Keyframe tab label. */
	val panelKeyframeTab: String = catalog.getValue("panel.keyframeTab")

	/** The attachment points tab label. */
	val panelAttachmentTab: String = catalog.getValue("panel.attachmentTab")

	/** The element name field placeholder. */
	val panelElementName: String = catalog.getValue("panel.elementName")

	/** The add element button label. */
	val panelAddElement: String = catalog.getValue("panel.addElement")

	/** The remove element button label. */
	val panelRemoveElement: String = catalog.getValue("panel.removeElement")

	/** The duplicate element button label. */
	val panelDuplicateElement: String = catalog.getValue("panel.duplicateElement")

	/** The tree Add button tooltip. */
	val tooltipTreeAdd: String = catalog.getValue("tooltip.treeAdd")

	/** The tree Remove button tooltip. */
	val tooltipTreeRemove: String = catalog.getValue("tooltip.treeRemove")

	/** The tree Duplicate button tooltip. */
	val tooltipTreeDuplicate: String = catalog.getValue("tooltip.treeDuplicate")

	/** The element name field tooltip. */
	val tooltipElementName: String = catalog.getValue("tooltip.elementName")

	/** The animation add-remove button tooltip. */
	val tooltipKeyframesAddRemove: String = catalog.getValue("tooltip.keyframesAddRemove")

	/** The animation duration field tooltip. */
	val tooltipKeyframesDuration: String = catalog.getValue("tooltip.keyframesDuration")

	/** The animation play-pause button tooltip. */
	val tooltipKeyframesPlayPause: String = catalog.getValue("tooltip.keyframesPlayPause")

	/** The animation previous-frame button tooltip. */
	val tooltipKeyframesPrevious: String = catalog.getValue("tooltip.keyframesPrevious")

	/** The animation next-frame button tooltip. */
	val tooltipKeyframesNext: String = catalog.getValue("tooltip.keyframesNext")

	/** The keyframe delete button tooltip. */
	val tooltipKeyframesDelete: String = catalog.getValue("tooltip.keyframesDelete")

	/** The keyframe duplicate button tooltip. */
	val tooltipKeyframesDuplicate: String = catalog.getValue("tooltip.keyframesDuplicate")

	/** The keyframe move-left button tooltip. */
	val tooltipKeyframesMoveLeft: String = catalog.getValue("tooltip.keyframesMoveLeft")

	/** The keyframe move-right button tooltip. */
	val tooltipKeyframesMoveRight: String = catalog.getValue("tooltip.keyframesMoveRight")

	/** The face texture clear button tooltip. */
	val tooltipFaceTextureClear: String = catalog.getValue("tooltip.faceTextureClear")

	/** The face texture copy button tooltip. */
	val tooltipFaceTextureCopy: String = catalog.getValue("tooltip.faceTextureCopy")

	/** The face texture paste button tooltip. */
	val tooltipFaceTexturePaste: String = catalog.getValue("tooltip.faceTexturePaste")

	/** The attachment point add button tooltip. */
	val tooltipAttachmentAdd: String = catalog.getValue("tooltip.attachmentAdd")

	/** The attachment point remove button tooltip. */
	val tooltipAttachmentRemove: String = catalog.getValue("tooltip.attachmentRemove")

	/** The element tree stub placeholder. */
	val stubTree: String = catalog.getValue("panel.stub.tree")

	/** The left keyframes stub placeholder. */
	val stubLeftKeyframes: String = catalog.getValue("panel.stub.leftKeyframes")

	/** The UV editor stub placeholder. */
	val stubUvEditor: String = catalog.getValue("panel.stub.uvEditor")

	/** The element panel stub placeholder. */
	val stubElement: String = catalog.getValue("panel.stub.element")

	/** The element size stub placeholder. */
	val stubElementSize: String = catalog.getValue("panel.stub.elementSize")

	/** The element position stub placeholder. */
	val stubElementPosition: String = catalog.getValue("panel.stub.elementPosition")

	/** The element rotation origin stub placeholder. */
	val stubElementRotationOrigin: String = catalog.getValue("panel.stub.elementRotationOrigin")

	/** The element rotation stub placeholder. */
	val stubElementRotation: String = catalog.getValue("panel.stub.elementRotation")

	/** The element properties stub placeholder. */
	val stubElementProperties: String = catalog.getValue("panel.stub.elementProperties")

	/** The face panel stub placeholder. */
	val stubFace: String = catalog.getValue("panel.stub.face")

	/** The element UV stub placeholder. */
	val stubElementUv: String = catalog.getValue("panel.stub.elementUv")

	/** The face UV stub placeholder. */
	val stubFaceUv: String = catalog.getValue("panel.stub.faceUv")

	/** The face texture stub placeholder. */
	val stubFaceTexture: String = catalog.getValue("panel.stub.faceTexture")

	/** The face properties stub placeholder. */
	val stubFaceProperties: String = catalog.getValue("panel.stub.faceProperties")

	/** The right keyframes stub placeholder. */
	val stubRightKeyframes: String = catalog.getValue("panel.stub.rightKeyframes")

	/** The keyframe offset stub placeholder. */
	val stubKeyframeOffset: String = catalog.getValue("panel.stub.keyframeOffset")

	/** The keyframe rotation stub placeholder. */
	val stubKeyframeRotation: String = catalog.getValue("panel.stub.keyframeRotation")

	/** The attachment points stub placeholder. */
	val stubAttachmentPoints: String = catalog.getValue("panel.stub.attachmentPoints")

	/** The attachment point position stub placeholder. */
	val stubAttachmentPointPos: String = catalog.getValue("panel.stub.attachmentPointPos")

	/** The attachment point rotation stub placeholder. */
	val stubAttachmentPointRot: String = catalog.getValue("panel.stub.attachmentPointRot")

	/** The animation selector stub placeholder. */
	val stubAnimationSelector: String = catalog.getValue("panel.stub.animationSelector")

	/** The texture dialog stub placeholder. */
	val stubTextureDialog: String = catalog.getValue("panel.stub.textureDialog")

	/** The Quick Controls dialog title. */
	val dialogQuickControlsTitle: String = catalog.getValue("dialog.quickControls.title")

	/** The Quick Controls dialog body. */
	val dialogControlsBody: String = catalog.getValue("dialog.controls.body")

	/** The Credits dialog title. */
	val dialogCreditsTitle: String = catalog.getValue("dialog.credits.title")

	/** The Credits dialog heading. */
	val dialogCreditsHeading: String = catalog.getValue("dialog.credits.heading")

	/** The Credits dialog subheading. */
	val dialogCreditsSubheading: String = catalog.getValue("dialog.credits.subheading")

	/** The Credits dialog body. */
	val dialogCreditsBody: String = catalog.getValue("dialog.credits.body")

	/** The Donate button label. */
	val dialogCreditsDonate: String = catalog.getValue("dialog.credits.donate")

	/** The Twitter button label. */
	val dialogCreditsTwitter: String = catalog.getValue("dialog.credits.twitter")

	/** The Facebook button label. */
	val dialogCreditsFacebook: String = catalog.getValue("dialog.credits.facebook")

	/** The Close button label. */
	val dialogClose: String = catalog.getValue("dialog.close")

	/** The Save button label. */
	val dialogSave: String = catalog.getValue("dialog.save")

	/** The Apply button label. */
	val dialogApply: String = catalog.getValue("dialog.apply")

	/** The Cancel button label. */
	val dialogCancel: String = catalog.getValue("dialog.cancel")

	/** The Duplicate button label. */
	val dialogDuplicate: String = catalog.getValue("dialog.duplicate")

	/** The Remove step parent button label. */
	val dialogRemoveStepParent: String = catalog.getValue("dialog.removeStepParent")

	/** The Element tree height dialog title. */
	val dialogElementTreeHeightTitle: String = catalog.getValue("dialog.elementTreeHeight.title")

	/** The Element tree height field label. */
	val dialogElementTreeHeightLabel: String = catalog.getValue("dialog.elementTreeHeight.label")

	/** The frame selection dialog title. */
	val dialogFrameSelectionTitle: String = catalog.getValue("dialog.frameSelection.title")

	/** The frame selection field label. */
	val dialogFrameSelectionLabel: String = catalog.getValue("dialog.frameSelection.label")

	/** The negative frame validation message. */
	val dialogFrameSelectionNegative: String = catalog.getValue("dialog.frameSelection.negative")

	/** The existing key frame validation message. */
	val dialogFrameSelectionExists: String = catalog.getValue("dialog.frameSelection.exists")

	/** The resize dialog title. */
	val dialogResizeTitle: String = catalog.getValue("dialog.resize.title")

	/** The resize multiplier label. */
	val dialogResizeLabel: String = catalog.getValue("dialog.resize.label")

	/** The resize dialog note. */
	val dialogResizeNote: String = catalog.getValue("dialog.resize.note")

	/** The Scale UV checkbox label. */
	val dialogResizeScaleUv: String = catalog.getValue("dialog.resize.scaleUv")

	/** The Scale UV checkbox tooltip. */
	val dialogResizeScaleUvTooltip: String = catalog.getValue("dialog.resize.scaleUv.tooltip")

	/** The step-parent dialog title. */
	val dialogStepParentTitle: String = catalog.getValue("dialog.stepParent.title")

	/** The step-parent selection label. */
	val dialogStepParentLabel: String = catalog.getValue("dialog.stepParent.label")

	/** The step-parent selection tooltip. */
	val dialogStepParentTooltip: String = catalog.getValue("dialog.stepParent.tooltip")

	/** The texture size dialog title. */
	val dialogTextureSizeTitle: String = catalog.getValue("dialog.textureSize.title")

	/** The texture pack resolution label. */
	val dialogTextureSizeRow1: String = catalog.getValue("dialog.textureSize.row1")

	/** The pixels-per-voxel explanatory line. */
	val dialogTextureSizeRow2: String = catalog.getValue("dialog.textureSize.row2")

	/** The UV-export explanatory line. */
	val dialogTextureSizeRow3: String = catalog.getValue("dialog.textureSize.row3")

	/** The texture width field label. */
	val dialogTextureSizeWidth: String = catalog.getValue("dialog.textureSize.width")

	/** The texture height field label. */
	val dialogTextureSizeHeight: String = catalog.getValue("dialog.textureSize.height")

	/** The multiple-of-eight validation message. */
	val dialogTextureSizeMultipleOfEight: String = catalog.getValue("dialog.textureSize.multipleOfEight")

	/** The invalid-values title. */
	val dialogTextureSizeInvalidValues: String = catalog.getValue("dialog.textureSize.invalidValues")

	/** The Imgur client-id dialog title. */
	val dialogImgurClientIdTitle: String = catalog.getValue("dialog.imgurClientId.title")

	/** The Imgur client-id field label. */
	val dialogImgurClientIdLabel: String = catalog.getValue("dialog.imgurClientId.label")

	/** The Imgur client-id explanatory note. */
	val dialogImgurClientIdNote: String = catalog.getValue("dialog.imgurClientId.note")

	/** The Imgur client-id save button label. */
	val dialogImgurClientIdSave: String = catalog.getValue("dialog.imgurClientId.save")

	/** The texture chooser dialog title. */
	val dialogTextureChooserTitle: String = catalog.getValue("dialog.textureChooser.title")

	/** The animation selector dialog title. */
	val dialogAnimationSelectorTitle: String = catalog.getValue("dialog.animationSelector.title")

	/** The open JSON picker title. */
	val filePickerOpenJson: String = catalog.getValue("filePicker.openJson")

	/** The import JSON picker title. */
	val filePickerImportJson: String = catalog.getValue("filePicker.importJson")

	/** The open backdrop picker title. */
	val filePickerOpenBackdrop: String = catalog.getValue("filePicker.openBackdrop")

	/** The open mount backdrop picker title. */
	val filePickerOpenMountBackdrop: String = catalog.getValue("filePicker.openMountBackdrop")

	/** The texture base path picker title. */
	val filePickerTexturePath: String = catalog.getValue("filePicker.texturePath")

	/** The shape base path picker title. */
	val filePickerShapePath: String = catalog.getValue("filePicker.shapePath")

	/** The color config path picker title. */
	val filePickerColorPath: String = catalog.getValue("filePicker.colorPath")

	/** The UV map output picker title. */
	val filePickerOutputUvMap: String = catalog.getValue("filePicker.outputUvMap")

	/** The screenshot output picker title. */
	val filePickerSaveScreenshot: String = catalog.getValue("filePicker.saveScreenshot")

	/** The GIF save picker title. */
	val filePickerSaveGif: String = catalog.getValue("filePicker.saveGif")

	/** The PNG animation save picker title. */
	val filePickerSavePng: String = catalog.getValue("filePicker.savePng")

	/** The JSON save picker title. */
	val filePickerSaveJson: String = catalog.getValue("filePicker.saveJson")

	/** The Export approve button label. */
	val filePickerExportUvMap: String = catalog.getValue("filePicker.exportUvMap")

	/** The Save approve button label. */
	val filePickerSave: String = catalog.getValue("filePicker.save")

	/** The generic save failure status. */
	val statusSaveFailed: String = catalog.getValue("status.saveFailed")

	/** The generic open failure status. */
	val statusOpenFailed: String = catalog.getValue("status.openFailed")

	/** The generic import failure status. */
	val statusImportFailed: String = catalog.getValue("status.importFailed")

	/** The reload textures status. */
	val statusReloadedTextures: String = catalog.getValue("status.reloadedTextures")

	/** The missing file picker status. */
	val statusNoFilePicker: String = catalog.getValue("status.noFilePicker")

	/** The not-yet-wired operation status. */
	val statusOperationNotAvailable: String = catalog.getValue("status.operationNotAvailable")

	/** The snow texture request status. */
	val statusSnowTextureRequested: String = catalog.getValue("status.snowTextureRequested")

	/** The unsaved changes prompt. */
	val statusDocumentUnsaved: String = catalog.getValue("status.documentUnsaved")

	/** The warning dialog title. */
	val statusWarning: String = catalog.getValue("status.warning")

	/** The crash dialog title. */
	val statusCrashTitle: String = catalog.getValue("status.crashTitle")

	/** The upload success title. */
	val statusUploadSuccessTitle: String = catalog.getValue("status.uploadSuccessTitle")

	/** The upload error title. */
	val statusUploadErrorTitle: String = catalog.getValue("status.uploadErrorTitle")

	/** The upload failure status. */
	val statusUploadFailed: String = catalog.getValue("status.uploadFailed")

	/** The placeholder shown when the viewport has no GL context. */
	val viewportUnavailable: String = catalog.getValue("viewport.unavailable")

	/** The tree add button label. */
	val treeAdd: String = catalog.getValue("tree.add")

	/** The tree remove button label. */
	val treeRemove: String = catalog.getValue("tree.remove")

	/** The tree duplicate button label. */
	val treeDuplicate: String = catalog.getValue("tree.duplicate")

	/** The empty tree message. */
	val treeEmpty: String = catalog.getValue("tree.empty")

	/** The element size section heading. */
	val elementSectionSize: String = catalog.getValue("element.section.size")

	/** The element position section heading. */
	val elementSectionPosition: String = catalog.getValue("element.section.position")

	/** The element rotation origin section heading. */
	val elementSectionOrigin: String = catalog.getValue("element.section.origin")

	/** The element rotation section heading. */
	val elementSectionRotation: String = catalog.getValue("element.section.rotation")

	/** The element properties section heading. */
	val elementSectionProperties: String = catalog.getValue("element.section.properties")

	/** The element width label. */
	val elementSizeWidth: String = catalog.getValue("element.size.width")

	/** The element height label. */
	val elementSizeHeight: String = catalog.getValue("element.size.height")

	/** The element depth label. */
	val elementSizeDepth: String = catalog.getValue("element.size.depth")

	/** The X axis label. */
	val elementAxisX: String = catalog.getValue("element.axis.x")

	/** The Y axis label. */
	val elementAxisY: String = catalog.getValue("element.axis.y")

	/** The Z axis label. */
	val elementAxisZ: String = catalog.getValue("element.axis.z")

	/** The element rescale checkbox label. */
	val elementRotationRescale: String = catalog.getValue("element.rotation.rescale")

	/** The element shade checkbox label. */
	val elementPropertiesShade: String = catalog.getValue("element.properties.shade")

	/** The element gradient shade checkbox label. */
	val elementPropertiesGradientShade: String = catalog.getValue("element.properties.gradientShade")

	/** The element render-in-editor checkbox label. */
	val elementPropertiesRenderInEditor: String = catalog.getValue("element.properties.renderInEditor")

	/** The element climate color map label. */
	val elementPropertiesClimateColorMap: String = catalog.getValue("element.properties.climateColorMap")

	/** The element season color map label. */
	val elementPropertiesSeasonColorMap: String = catalog.getValue("element.properties.seasonColorMap")

	/** The element render pass label. */
	val elementPropertiesRenderPass: String = catalog.getValue("element.properties.renderPass")

	/** The element Z-offset label. */
	val elementPropertiesZOffset: String = catalog.getValue("element.properties.zOffset")

	/** The element step parent label. */
	val elementPropertiesStepParent: String = catalog.getValue("element.properties.stepParent")

	/** The unset step parent label. */
	val elementPropertiesStepParentUnset: String = catalog.getValue("element.properties.stepParentUnset")

	/** The default render pass option label. */
	val elementRenderPassDefault: String = catalog.getValue("element.renderPass.default")

	/** The opaque render pass option label. */
	val elementRenderPassOpaque: String = catalog.getValue("element.renderPass.opaque")

	/** The opaque no-cull render pass option label. */
	val elementRenderPassOpaqueNoCull: String = catalog.getValue("element.renderPass.opaqueNoCull")

	/** The blended no-cull render pass option label. */
	val elementRenderPassBlendNoCull: String = catalog.getValue("element.renderPass.blendNoCull")

	/** The transparent render pass option label. */
	val elementRenderPassTransparent: String = catalog.getValue("element.renderPass.transparent")

	/** The liquid render pass option label. */
	val elementRenderPassLiquid: String = catalog.getValue("element.renderPass.liquid")

	/** The top-soil render pass option label. */
	val elementRenderPassTopSoil: String = catalog.getValue("element.renderPass.topSoil")

	/** The meta render pass option label. */
	val elementRenderPassMeta: String = catalog.getValue("element.renderPass.meta")

	/** The face side section heading. */
	val faceSectionSide: String = catalog.getValue("face.section.side")

	/** The face UV section heading. */
	val faceSectionUv: String = catalog.getValue("face.section.uv")

	/** The face texture section heading. */
	val faceSectionTexture: String = catalog.getValue("face.section.texture")

	/** The face properties section heading. */
	val faceSectionProperties: String = catalog.getValue("face.section.properties")

	/** The element UV section heading. */
	val faceSectionElementUv: String = catalog.getValue("face.section.elementUv")

	/** The face rotation section heading. */
	val faceSectionRotation: String = catalog.getValue("face.section.rotation")

	/** The north face label. */
	val faceSideNorth: String = catalog.getValue("face.side.north")

	/** The east face label. */
	val faceSideEast: String = catalog.getValue("face.side.east")

	/** The south face label. */
	val faceSideSouth: String = catalog.getValue("face.side.south")

	/** The west face label. */
	val faceSideWest: String = catalog.getValue("face.side.west")

	/** The up face label. */
	val faceSideUp: String = catalog.getValue("face.side.up")

	/** The down face label. */
	val faceSideDown: String = catalog.getValue("face.side.down")

	/** The face U start label. */
	val faceUvStartU: String = catalog.getValue("face.uv.startU")

	/** The face V start label. */
	val faceUvStartV: String = catalog.getValue("face.uv.startV")

	/** The face U end label. */
	val faceUvEndU: String = catalog.getValue("face.uv.endU")

	/** The face V end label. */
	val faceUvEndV: String = catalog.getValue("face.uv.endV")

	/** The face auto-resolution checkbox label. */
	val faceUvAutoUV: String = catalog.getValue("face.uv.autoUV")

	/** The face snap-UV checkbox label. */
	val faceUvSnapUV: String = catalog.getValue("face.uv.snapUV")

	/** The face texture code label. */
	val faceTextureCode: String = catalog.getValue("face.texture.code")

	/** The face texture clear label. */
	val faceTextureClear: String = catalog.getValue("face.texture.clear")

	/** The face texture copy label. */
	val faceTextureCopy: String = catalog.getValue("face.texture.copy")

	/** The face texture paste label. */
	val faceTexturePaste: String = catalog.getValue("face.texture.paste")

	/** The no-texture label. */
	val faceTextureNone: String = catalog.getValue("face.texture.none")

	/** The empty texture list message. */
	val faceTextureEmpty: String = catalog.getValue("face.texture.empty")

	/** The missing texture label. */
	val faceTextureMissing: String = catalog.getValue("face.texture.missing")

	/** The face enabled checkbox label. */
	val facePropertiesEnabled: String = catalog.getValue("face.properties.enabled")

	/** The face cull-face checkbox label. */
	val facePropertiesCullface: String = catalog.getValue("face.properties.cullface")

	/** The face frostable checkbox label. */
	val facePropertiesFrostable: String = catalog.getValue("face.properties.frostable")

	/** The face glow label. */
	val facePropertiesGlow: String = catalog.getValue("face.properties.glow")

	/** The face reflective mode label. */
	val facePropertiesReflectiveMode: String = catalog.getValue("face.properties.reflectiveMode")

	/** The face wind data label. */
	val facePropertiesWindData: String = catalog.getValue("face.properties.windData")

	/** The not-reflective option label. */
	val faceReflectiveNotReflective: String = catalog.getValue("face.reflective.notReflective")

	/** The weakly random reflective option label. */
	val faceReflectiveWeaklyRandom: String = catalog.getValue("face.reflective.weaklyRandom")

	/** The weakly reflective option label. */
	val faceReflectiveWeakly: String = catalog.getValue("face.reflective.weakly")

	/** The strongly reflective option label. */
	val faceReflectiveStrongly: String = catalog.getValue("face.reflective.strongly")

	/** The default wind mode option label. */
	val faceWindDefault: String = catalog.getValue("face.wind.default")

	/** The no-wind wind mode option label. */
	val faceWindNoWind: String = catalog.getValue("face.wind.noWind")

	/** The weak-wind wind mode option label. */
	val faceWindWeakWind: String = catalog.getValue("face.wind.weakWind")

	/** The normal-wind wind mode option label. */
	val faceWindNormalWind: String = catalog.getValue("face.wind.normalWind")

	/** The leaves wind mode option label. */
	val faceWindLeaves: String = catalog.getValue("face.wind.leaves")

	/** The bend wind mode option label. */
	val faceWindBend: String = catalog.getValue("face.wind.bend")

	/** The tall-bend wind mode option label. */
	val faceWindTallBend: String = catalog.getValue("face.wind.tallBend")

	/** The water wind mode option label. */
	val faceWindWater: String = catalog.getValue("face.wind.water")

	/** The extra-weak wind mode option label. */
	val faceWindExtraWeakWind: String = catalog.getValue("face.wind.extraWeakWind")

	/** The fruit wind mode option label. */
	val faceWindFruit: String = catalog.getValue("face.wind.fruit")

	/** The weak-wind-no-bend option label. */
	val faceWindWeakWindNoBend: String = catalog.getValue("face.wind.weakWindNoBend")

	/** The inverse-bend wind mode option label. */
	val faceWindInverseBend: String = catalog.getValue("face.wind.inverseBend")

	/** The waterplant wind mode option label. */
	val faceWindWaterplant: String = catalog.getValue("face.wind.waterplant")

	/** The follow-water-waves wind mode option label. */
	val faceWindFollowWaterWaves: String = catalog.getValue("face.wind.followWaterWaves")

	/** The weak-wind-reduced-alpha wind mode option label. */
	val faceWindWeakReducedAlpha: String = catalog.getValue("face.wind.weakReducedAlpha")

	/** The auto-unwrap checkbox label. */
	val faceElementUvAutoUnwrap: String = catalog.getValue("face.elementUv.autoUnwrap")

	/** The alternate unwrap direction checkbox label. */
	val faceElementUvAlternateUnwrap: String = catalog.getValue("face.elementUv.alternateUnwrap")

	/** The element UV position heading. */
	val faceElementUvPositionTitle: String = catalog.getValue("face.elementUv.positionTitle")

	/** The UV unwrap order heading. */
	val faceElementUvUnwrapOrder: String = catalog.getValue("face.elementUv.unwrapOrder")

	/** The compact unwrap option label. */
	val faceUnwrapCompact: String = catalog.getValue("face.unwrap.compact")

	/** The north-is-front unwrap option label. */
	val faceUnwrapNorthFront: String = catalog.getValue("face.unwrap.northFront")

	/** The east-is-front unwrap option label. */
	val faceUnwrapEastFront: String = catalog.getValue("face.unwrap.eastFront")

	/** The south-is-front unwrap option label. */
	val faceUnwrapSouthFront: String = catalog.getValue("face.unwrap.southFront")

	/** The west-is-front unwrap option label. */
	val faceUnwrapWestFront: String = catalog.getValue("face.unwrap.westFront")

	/** The up-is-front unwrap option label. */
	val faceUnwrapUpFront: String = catalog.getValue("face.unwrap.upFront")

	/** The down-is-front unwrap option label. */
	val faceUnwrapDownFront: String = catalog.getValue("face.unwrap.downFront")

	/** The up-is-front Saraty unwrap option label. */
	val faceUnwrapUpFrontSaraty: String = catalog.getValue("face.unwrap.upFrontSaraty")

	/**
	 * Builds one rotated-side unwrap option label.
	 *
	 * @param String sideName The rotated side display name.
	 * @return String The side-is-front label.
	 */
	fun faceUnwrapSideFront(sideName: String): String =
		catalog.getValue("face.unwrap.sideFront").replace("{0}", sideName)

	/**
	 * Builds the rotated-side Saraty unwrap option label.
	 *
	 * @param String sideName The rotated side display name.
	 * @return String The side-is-front Saraty label.
	 */
	fun faceUnwrapSideFrontSaraty(sideName: String): String =
		catalog.getValue("face.unwrap.sideFrontSaraty").replace("{0}", sideName)

	/**
	 * Builds the mount animation list caption carrying the synchronized mount frame.
	 *
	 * @param Int frameNumber The mount backdrop current frame.
	 * @return String The caption text.
	 */
	fun keyframesMountAnimationFrame(frameNumber: Int): String =
		catalog.getValue("keyframes.mountAnimationFrame").replace("{0}", frameNumber.toString())

	/**
	 * Builds one quarter-turn rotation option label in degrees.
	 *
	 * @param Int degrees The rotation in degrees.
	 * @return String The label with the degree sign.
	 */
	fun faceRotationLabel(degrees: Int): String = catalog.getValue("face.rotation.label").replace("{0}", degrees.toString())

	/**
	 * Builds one wind-vertex picker label from its zero-based vertex index.
	 *
	 * @param Int vertexIndex The zero-based wind vertex index.
	 * @return String The numbered wind-mode label.
	 */
	fun faceWindModeLabel(vertexIndex: Int): String = catalog.getValue("face.properties.windMode").replace("{0}", (vertexIndex + 1).toString())

	/**
	 * Builds the window title from the document name and dirty marker.
	 *
	 * @param String documentName The display name of the open document.
	 * @param Boolean dirty Whether the document has unsaved changes.
	 * @return String The full window title.
	 */
	fun windowTitle(documentName: String, dirty: Boolean): String {
		val separator = if (dirty) " * " else " - "

		return documentName + separator + appTitle
	}

	/**
	 * Builds the saved status message naming the destination.
	 *
	 * @param String path The saved path.
	 * @return String The status line.
	 */
	fun statusSaved(path: String): String = catalog.getValue("status.saved").replace("{0}", path)

	/**
	 * Builds the opened status message naming the source.
	 *
	 * @param String path The opened path.
	 * @return String The status line.
	 */
	fun statusOpened(path: String): String = catalog.getValue("status.opened").replace("{0}", path)

	/**
	 * Builds the triangle count status message.
	 *
	 * @param Int triangles The triangle count.
	 * @return String The status line.
	 */
	fun statusTriangleCount(triangles: Int): String = catalog.getValue("status.triangleCount").replace("{0}", triangles.toString())

	/**
	 * Builds the upload success message with the copied link.
	 *
	 * @param String link The uploaded image link.
	 * @return String The status line.
	 */
	fun statusUploadSucceeded(link: String): String = catalog.getValue("status.uploadSucceeded").replace("{0}", link)

	/**
	 * Builds the screenshot saved status message.
	 *
	 * @param String path The screenshot path.
	 * @return String The status line.
	 */
	fun statusScreenshotSaved(path: String): String = catalog.getValue("status.screenshotSaved").replace("{0}", path)

	/**
	 * Builds the UV map exported status message.
	 *
	 * @param String path The UV map path.
	 * @return String The status line.
	 */
	fun statusUvMapExported(path: String): String = catalog.getValue("status.uvMapExported").replace("{0}", path)

	/**
	 * Builds the animation exported status message.
	 *
	 * @param String path The exported path.
	 * @return String The status line.
	 */
	fun statusAnimationExported(path: String): String = catalog.getValue("status.animationExported").replace("{0}", path)

	/**
	 * Builds the crash body text for an exception description.
	 *
	 * @param String exception The exception description.
	 * @return String The dialog body.
	 */
	fun statusCrashBody(exception: String): String = catalog.getValue("status.crashBody").replace("{0}", exception)

	/**
	 * Builds the main-loop crash body text for an exception description.
	 *
	 * @param String exception The exception description.
	 * @return String The dialog body.
	 */
	fun statusMainLoopCrashBody(exception: String): String = catalog.getValue("status.mainLoopCrashBody").replace("{0}", exception)

	/** The attachment points panel title. */
	val attachmentPointsTitle: String = catalog.getValue("attachment.points.title")

	/** The attachment points empty state when no element is selected. */
	val attachmentPointsNoElement: String = catalog.getValue("attachment.points.noElement")

	/** The attachment points empty state when the element has no points. */
	val attachmentPointsEmpty: String = catalog.getValue("attachment.points.empty")

	/** The add attachment point button label. */
	val attachmentPointsAdd: String = catalog.getValue("attachment.points.add")

	/** The remove attachment point button label. */
	val attachmentPointsRemove: String = catalog.getValue("attachment.points.remove")

	/** The attachment point code field label. */
	val attachmentPointCodeLabel: String = catalog.getValue("attachment.points.code")

	/** The duplicate attachment point code warning. */
	val attachmentPointCodeInUse: String = catalog.getValue("attachment.points.codeInUse")

	/** The attachment point position panel title. */
	val attachmentPositionTitle: String = catalog.getValue("attachment.position.title")

	/** The attachment point rotation panel title. */
	val attachmentRotationTitle: String = catalog.getValue("attachment.rotation.title")

	/** The X axis label. */
	val attachmentAxisX: String = catalog.getValue("attachment.axis.x")

	/** The Y axis label. */
	val attachmentAxisY: String = catalog.getValue("attachment.axis.y")

	/** The Z axis label. */
	val attachmentAxisZ: String = catalog.getValue("attachment.axis.z")

	/** The single-axis increase button label. */
	val attachmentStepIncrease: String = catalog.getValue("attachment.step.increase")

	/** The single-axis decrease button label. */
	val attachmentStepDecrease: String = catalog.getValue("attachment.step.decrease")

	/**
	 * Builds the axis-specific increase button label.
	 *
	 * @param String axis The axis label.
	 * @return String The button label.
	 */
	fun attachmentIncreaseAxis(axis: String): String = catalog.getValue("attachment.position.increaseAxis").replace("{0}", axis)

	/**
	 * Builds the axis-specific decrease button label.
	 *
	 * @param String axis The axis label.
	 * @return String The button label.
	 */
	fun attachmentDecreaseAxis(axis: String): String = catalog.getValue("attachment.position.decreaseAxis").replace("{0}", axis)

	/** The loaded textures section title in the chooser. */
	val textureChooserTexturesTitle: String = catalog.getValue("texture.chooser.texturesTitle")

	/** The missing textures section title in the chooser. */
	val textureChooserMissingTitle: String = catalog.getValue("texture.chooser.missingTitle")

	/** The empty texture list message. */
	val textureChooserNoTextures: String = catalog.getValue("texture.chooser.noTextures")

	/** The prompt shown before a texture is selected. */
	val textureChooserSelectPrompt: String = catalog.getValue("texture.chooser.selectPrompt")

	/** The placeholder shown when a texture has no file path. */
	val textureNoPath: String = catalog.getValue("texture.chooser.noPath")

	/** The missing texture badge label. */
	val textureMissingLabel: String = catalog.getValue("texture.chooser.missingLabel")

	/** The preview placeholder when an image cannot be decoded. */
	val texturePreviewUnavailable: String = catalog.getValue("texture.chooser.previewUnavailable")

	/** The selected texture code field label. */
	val textureCodeLabel: String = catalog.getValue("texture.chooser.codeLabel")

	/** The empty texture code warning. */
	val textureCodeEmpty: String = catalog.getValue("texture.chooser.codeEmpty")

	/** The duplicate texture code warning. */
	val textureCodeInUse: String = catalog.getValue("texture.chooser.codeInUse")

	/** The selected texture size section title. */
	val textureSelectedSizeTitle: String = catalog.getValue("texture.chooser.selectedSizeTitle")

	/** The default texture size section title. */
	val textureDefaultSizeTitle: String = catalog.getValue("texture.chooser.defaultSizeTitle")

	/** The apply selected texture size button label. */
	val textureApplySelectedSize: String = catalog.getValue("texture.chooser.applySelectedSize")

	/** The apply default texture size button label. */
	val textureApplyDefaultSize: String = catalog.getValue("texture.chooser.applyDefaultSize")

	/** The texture import button label. */
	val textureImportLabel: String = catalog.getValue("texture.chooser.importLabel")

	/** The texture import picker title. */
	val textureImportTitle: String = catalog.getValue("texture.chooser.importTitle")

	/** The texture import read failure message. */
	val textureImportReadFailed: String = catalog.getValue("texture.chooser.importReadFailed")

	/** The texture import invalid PNG message. */
	val textureImportInvalidPng: String = catalog.getValue("texture.chooser.importInvalidPng")

	/**
	 * Builds the missing texture path detail line.
	 *
	 * @param String path The missing texture sub-path.
	 * @return String The detail line.
	 */
	fun textureMissingPath(path: String): String = catalog.getValue("texture.chooser.missingPath").replace("{0}", path)

	/**
	 * Builds the pixel dimension label for a texture.
	 *
	 * @param Int width The image width in pixels.
	 * @param Int height The image height in pixels.
	 * @return String The formatted pixel size.
	 */
	fun texturePixelSize(width: Int, height: Int): String =
		catalog.getValue("texture.chooser.pixelSize").replace("{0}", width.toString()).replace("{1}", height.toString())

	/**
	 * Builds the voxel size label for a texture.
	 *
	 * @param Int width The texture width in voxels.
	 * @param Int height The texture height in voxels.
	 * @return String The formatted voxel size.
	 */
	fun textureVoxelSize(width: Int, height: Int): String =
		catalog.getValue("texture.chooser.voxelSize").replace("{0}", width.toString()).replace("{1}", height.toString())

	/**
	 * Builds the invalid texture import size message.
	 *
	 * @param Int width The image width in pixels.
	 * @param Int height The image height in pixels.
	 * @return String The refusal message.
	 */
	fun textureImportInvalidSize(width: Int, height: Int): String =
		catalog.getValue("texture.chooser.importInvalidSize").replace("{0}", width.toString()).replace("{1}", height.toString())

	/** The animation section caption. */
	val keyframesAnimation: String = catalog.getValue("keyframes.animation")

	/** The add or remove animation button label. */
	val keyframesAddRemove: String = catalog.getValue("keyframes.addRemove")

	/** The mount backdrop animation list caption. */
	val keyframesMountAnimations: String = catalog.getValue("keyframes.mountAnimations")

	/** The main backdrop animation list caption. */
	val keyframesBackdropAnimations: String = catalog.getValue("keyframes.backdropAnimations")

	/** The animation duration field label. */
	val keyframesDuration: String = catalog.getValue("keyframes.duration")

	/** The confirmation button for shortening an animation. */
	val keyframesProceed: String = catalog.getValue("keyframes.proceed")

	/** The play transport button label. */
	val keyframesPlay: String = catalog.getValue("keyframes.play")

	/** The pause transport button label. */
	val keyframesPause: String = catalog.getValue("keyframes.pause")

	/** The previous-frame transport button label. */
	val keyframesPrevious: String = catalog.getValue("keyframes.previous")

	/** The next-frame transport button label. */
	val keyframesNext: String = catalog.getValue("keyframes.next")

	/** The key frame table caption. */
	val keyframesKeyFrames: String = catalog.getValue("keyframes.keyFrames")

	/** The frame number table column caption. */
	val keyframesFrameNumber: String = catalog.getValue("keyframes.frameNumber")

	/** The position channel table flag. */
	val keyframesPositionFlag: String = catalog.getValue("keyframes.positionFlag")

	/** The rotation channel table flag. */
	val keyframesRotationFlag: String = catalog.getValue("keyframes.rotationFlag")

	/** The stretch channel table flag. */
	val keyframesStretchFlag: String = catalog.getValue("keyframes.stretchFlag")

	/** The empty key frame table message. */
	val keyframesEmpty: String = catalog.getValue("keyframes.empty")

	/** The delete key frame button label. */
	val keyframesDelete: String = catalog.getValue("keyframes.delete")

	/** The duplicate key frame button label. */
	val keyframesDuplicate: String = catalog.getValue("keyframes.duplicate")

	/** The move frame left button label. */
	val keyframesMoveLeft: String = catalog.getValue("keyframes.moveLeft")

	/** The move frame right button label. */
	val keyframesMoveRight: String = catalog.getValue("keyframes.moveRight")

	/** The treadmill checkbox label. */
	val keyframesTreadmill: String = catalog.getValue("keyframes.treadmill")

	/** The treadmill speed field label. */
	val keyframesTreadmillSpeed: String = catalog.getValue("keyframes.treadmillSpeed")

	/** The keyframe selection hint. */
	val keyframesNoSelection: String = catalog.getValue("keyframes.noSelection")

	/** The missing current key frame hint. */
	val keyframesNoKeyFrame: String = catalog.getValue("keyframes.noKeyFrame")

	/** The Position channel caption. */
	val keyframesPosition: String = catalog.getValue("keyframes.position")

	/** The Rotation channel caption. */
	val keyframesRotation: String = catalog.getValue("keyframes.rotation")

	/** The Stretch channel caption. */
	val keyframesStretch: String = catalog.getValue("keyframes.stretch")

	/** The XYZ rotation section caption. */
	val keyframesXyzRotation: String = catalog.getValue("keyframes.xyzRotation")

	/** The shortest rotation X toggle label. */
	val keyframesShortestRotationX: String = catalog.getValue("keyframes.shortestRotationX")

	/** The shortest rotation Y toggle label. */
	val keyframesShortestRotationY: String = catalog.getValue("keyframes.shortestRotationY")

	/** The shortest rotation Z toggle label. */
	val keyframesShortestRotationZ: String = catalog.getValue("keyframes.shortestRotationZ")

	/** The increase-step button label. */
	val keyframesIncrease: String = catalog.getValue("keyframes.increase")

	/** The decrease-step button label. */
	val keyframesDecrease: String = catalog.getValue("keyframes.decrease")

	/** The X axis label. */
	val keyframesAxisX: String = catalog.getValue("keyframes.axisX")

	/** The Y axis label. */
	val keyframesAxisY: String = catalog.getValue("keyframes.axisY")

	/** The Z axis label. */
	val keyframesAxisZ: String = catalog.getValue("keyframes.axisZ")

	/** The empty animation list hint. */
	val animationsEmpty: String = catalog.getValue("animations.empty")

	/** The new animation button label. */
	val animationsNew: String = catalog.getValue("animations.new")

	/** The delete animation button label. */
	val animationsDelete: String = catalog.getValue("animations.delete")

	/** The delete animation confirmation text. */
	val animationsDeleteConfirm: String = catalog.getValue("animations.deleteConfirm")

	/** The delete animation confirm button label. */
	val animationsConfirmDelete: String = catalog.getValue("animations.confirmDelete")

	/** The delete animation cancel button label. */
	val animationsCancel: String = catalog.getValue("animations.cancel")

	/** The animation name field label. */
	val animationsName: String = catalog.getValue("animations.name")

	/** The animation code field label. */
	val animationsCode: String = catalog.getValue("animations.code")

	/** The animation version selector label. */
	val animationsVersion: String = catalog.getValue("animations.version")

	/** The animation version zero label. */
	val animationsVersionZero: String = catalog.getValue("animations.versionZero")

	/** The animation version one label. */
	val animationsVersionOne: String = catalog.getValue("animations.versionOne")

	/** The activity-stopped handling label. */
	val animationsOnActivityStopped: String = catalog.getValue("animations.onActivityStopped")

	/** The animation-ended handling label. */
	val animationsOnAnimationEnd: String = catalog.getValue("animations.onAnimationEnd")

	/** The duplicate animation name error. */
	val animationsDuplicateName: String = catalog.getValue("animations.duplicateName")

	/** The UV canvas no-texture panel label. */
	val uvNoTexture: String = catalog.getValue("uv.noTexture")

	/** The empty UV canvas hint. */
	val uvEmpty: String = catalog.getValue("uv.empty")

	/**
	 * Builds the current-frame indicator text.
	 *
	 * @param Int frameNumber The current frame number.
	 * @param Int quantityFrames The animation frame count.
	 * @return String The formatted frame indicator.
	 */
	fun keyframesFrameIndicator(frameNumber: Int, quantityFrames: Int): String =
		catalog
			.getValue("keyframes.frameIndicator")
			.replace("{0}", frameNumber.toString())
			.replace("{1}", quantityFrames.toString())

	/**
	 * Builds the duration warning naming the frame threshold.
	 *
	 * @param Int frameNumber The new frame count.
	 * @return String The warning text.
	 */
	fun keyframesShortenWarning(frameNumber: Int): String =
		catalog.getValue("keyframes.shortenWarning").replace("{0}", frameNumber.toString())

	/** The unsaved-changes exit confirmation title. */
	val dialogConfirmExitTitle: String = catalog.getValue("dialog.confirmExit.title")

	/** The unsaved-changes exit confirmation message. */
	val dialogConfirmExitMessage: String = catalog.getValue("dialog.confirmExit.message")

	/** The discard button label on the exit confirmation. */
	val dialogConfirmExitDiscard: String = catalog.getValue("dialog.confirmExit.discard")

	/** The reloaded color config status. */
	val statusColorConfigLoaded: String = catalog.getValue("status.colorConfigLoaded")

	/** The missing color config status. */
	val statusColorConfigNotFound: String = catalog.getValue("status.colorConfigNotFound")

	/** The color config read failure status. */
	val statusColorConfigFailed: String = catalog.getValue("status.colorConfigFailed")

	/** The Settings menu item. */
	val menuSettings: String = catalog.getValue("menu.settings")

	/** The Settings menu item tooltip. */
	val menuSettingsTooltip: String = catalog.getValue("menu.settings.tooltip")

	/** The Command Palette menu item. */
	val menuCommandPalette: String = catalog.getValue("menu.commandPalette")

	/** The Command Palette menu item tooltip. */
	val menuCommandPaletteTooltip: String = catalog.getValue("menu.commandPalette.tooltip")

	/** The tree New Group button label. */
	val treeAddGroup: String = catalog.getValue("tree.addGroup")

	/** The tree New Cube button label. */
	val treeAddCube: String = catalog.getValue("tree.addCube")

	/** The tree Expand All button label. */
	val treeExpandAll: String = catalog.getValue("tree.expandAll")

	/** The tree Collapse All button label. */
	val treeCollapseAll: String = catalog.getValue("tree.collapseAll")

	/** The tree filter field placeholder. */
	val treeFilterPlaceholder: String = catalog.getValue("tree.filterPlaceholder")

	/** The tree filter clear affordance label. */
	val treeClearFilter: String = catalog.getValue("tree.clearFilter")

	/** The tree rename action label. */
	val treeRename: String = catalog.getValue("tree.rename")

	/** The tree ungroup action label. */
	val treeUngroup: String = catalog.getValue("tree.ungroup")

	/** The tree delete group label. */
	val treeDeleteGroup: String = catalog.getValue("tree.deleteGroup")

	/** The tree delete group and contents label. */
	val treeDeleteGroupContents: String = catalog.getValue("tree.deleteGroupContents")

	/** The tree new nested group label. */
	val treeNewGroupHere: String = catalog.getValue("tree.newGroupHere")

	/** The tree new cube inside group label. */
	val treeNewCubeInside: String = catalog.getValue("tree.newCubeInside")

	/** The tree group selected elements label. */
	val treeGroupSelected: String = catalog.getValue("tree.groupSelected")

	/** The root drop zone label. */
	val treeRootDrop: String = catalog.getValue("tree.rootDrop")

	/** The tree visibility toggle label. */
	val treeToggleVisibility: String = catalog.getValue("tree.toggleVisibility")

	/** The tree New Group button tooltip. */
	val tooltipTreeAddGroup: String = catalog.getValue("tooltip.treeAddGroup")

	/** The tree New Cube button tooltip. */
	val tooltipTreeAddCube: String = catalog.getValue("tooltip.treeAddCube")

	/** The tree Expand All button tooltip. */
	val tooltipTreeExpandAll: String = catalog.getValue("tooltip.treeExpandAll")

	/** The tree Collapse All button tooltip. */
	val tooltipTreeCollapseAll: String = catalog.getValue("tooltip.treeCollapseAll")
}