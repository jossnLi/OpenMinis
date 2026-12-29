package com.openminis.app.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush as ComposeBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app's icon set: 24x24 grid, 2.4dp monoline strokes with round caps and joins,
 * no fills and no background containers. Replaces the Material icon set so every
 * screen draws the same visual language; geometry is derived from the Lucide set.
 *
 * Icons carry no colour of their own: [androidx.compose.material3.Icon] tints the
 * stroked vector, so callers keep using MaterialTheme colours.
 */
object AppIcons {

    private const val STROKE_WIDTH = 2.4f


    private fun mono(name: String, vararg pathData: String): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        pathData.forEach { d ->
            builder.addPath(
                pathData = addPathNodes(d),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return builder.build()
    }

    val Accessibility: ImageVector by lazy { mono("Accessibility", "M13.76 17.5a5 5 0 0 0-6.88-6", "M18 19v-5.78a1 1 0 0 0-1.196-.98L13 13", "M4.24 14.5a5 5 0 0 0 6.88 6", "m5 8 2.527-2.527a1 1 0 0 1 1.091-.215l4.802 2a.5.5 0 0 1 .215.753L11.14 11.5", "M15,4a1,1 0 1,0 2,0a1,1 0 1,0 -2,0") }
    val AccountTree: ImageVector by lazy { mono("AccountTree", "M15 6a9 9 0 0 0-9 9V3", "M15,6a3,3 0 1,0 6,0a3,3 0 1,0 -6,0", "M3,18a3,3 0 1,0 6,0a3,3 0 1,0 -6,0") }
    val Add: ImageVector by lazy { mono("Add", "M5 12h14", "M12 5v14") }
    val AddComment: ImageVector by lazy { mono("AddComment", "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z", "M12 8v6", "M9 11h6") }
    val AddPhotoAlternate: ImageVector by lazy { mono("AddPhotoAlternate", "M16 5h6", "M19 2v6", "M21 11.5V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h7.5", "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21", "M7,9a2,2 0 1,0 4,0a2,2 0 1,0 -4,0") }
    val AddToHomeScreen: ImageVector by lazy { mono("AddToHomeScreen", "M12 18h.01", "M8,2h8a2,2 0 0,1 2,2v16a2,2 0 0,1 -2,2h-8a2,2 0 0,1 -2,-2v-16a2,2 0 0,1 2,-2Z") }
    val AlarmOff: ImageVector by lazy { mono("AlarmOff", "M6.87 6.87a8 8 0 1 0 11.26 11.26", "M19.9 14.25a8 8 0 0 0-9.15-9.15", "m22 6-3-3", "M6.26 18.67 4 21", "m2 2 20 20", "M4 4 2 6") }
    val AltRoute: ImageVector by lazy { mono("AltRoute", "M9 5h8.5a1 1 0 0 1 0 7h-11a1 1 0 0 0 0 7H15", "M15,19a3,3 0 1,0 6,0a3,3 0 1,0 -6,0", "M3,5a3,3 0 1,0 6,0a3,3 0 1,0 -6,0") }
    val Android: ImageVector by lazy { mono("Android", "M12 18h.01", "M8,2h8a2,2 0 0,1 2,2v16a2,2 0 0,1 -2,2h-8a2,2 0 0,1 -2,-2v-16a2,2 0 0,1 2,-2Z") }
    val Apps: ImageVector by lazy { mono("Apps", "M4,3h5a1,1 0 0,1 1,1v5a1,1 0 0,1 -1,1h-5a1,1 0 0,1 -1,-1v-5a1,1 0 0,1 1,-1Z", "M15,3h5a1,1 0 0,1 1,1v5a1,1 0 0,1 -1,1h-5a1,1 0 0,1 -1,-1v-5a1,1 0 0,1 1,-1Z", "M15,14h5a1,1 0 0,1 1,1v5a1,1 0 0,1 -1,1h-5a1,1 0 0,1 -1,-1v-5a1,1 0 0,1 1,-1Z", "M4,14h5a1,1 0 0,1 1,1v5a1,1 0 0,1 -1,1h-5a1,1 0 0,1 -1,-1v-5a1,1 0 0,1 1,-1Z") }
    val AppShortcut: ImageVector by lazy { mono("AppShortcut", "M14 4v4", "M18 4v4", "M2 8h20", "M4,4h16a2,2 0 0,1 2,2v12a2,2 0 0,1 -2,2h-16a2,2 0 0,1 -2,-2v-12a2,2 0 0,1 2,-2Z") }
    val Archive: ImageVector by lazy { mono("Archive", "M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8", "M10 12h4", "M3,3h18a1,1 0 0,1 1,1v3a1,1 0 0,1 -1,1h-18a1,1 0 0,1 -1,-1v-3a1,1 0 0,1 1,-1Z") }
    val ArrowCircleDown: ImageVector by lazy { mono("ArrowCircleDown", "M12 8v8", "m8 12 4 4 4-4", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val ArrowDownward: ImageVector by lazy { mono("ArrowDownward", "M12 5v14", "m19 12-7 7-7-7") }
    val ArrowDropDown: ImageVector by lazy { mono("ArrowDropDown", "m6 9 6 6 6-6") }
    val ArrowForward: ImageVector by lazy { mono("ArrowForward", "M5 12h14", "m12 5 7 7-7 7") }
    val ArrowUpward: ImageVector by lazy { mono("ArrowUpward", "m5 12 7-7 7 7", "M12 19V5") }
    val Article: ImageVector by lazy { mono("Article", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5", "M10 9H8", "M16 13H8", "M16 17H8") }
    val AudioFile: ImageVector by lazy { mono("AudioFile", "M4 6.835V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.706.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2h-.343", "M14 2v5a1 1 0 0 0 1 1h5", "M2 19a2 2 0 0 1 4 0v1a2 2 0 0 1-4 0v-4a6 6 0 0 1 12 0v4a2 2 0 0 1-4 0v-1a2 2 0 0 1 4 0") }
    val Audiotrack: ImageVector by lazy { mono("Audiotrack", "M21 16V3a1 1 0 0 0-1.28-.96l-10 2.917a1 1 0 0 0-.72.96V19", "M15,16a3,3 0 1,0 6,0a3,3 0 1,0 -6,0", "M3,19a3,3 0 1,0 6,0a3,3 0 1,0 -6,0") }
    val AutoAwesome: ImageVector by lazy { mono("AutoAwesome", "M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z", "M20 2v4", "M22 4h-4", "M2,20a2,2 0 1,0 4,0a2,2 0 1,0 -4,0") }
    val Autorenew: ImageVector by lazy { mono("Autorenew", "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8", "M21 3v5h-5", "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16", "M8 16H3v5") }
    val Backspace: ImageVector by lazy { mono("Backspace", "M10 5a2 2 0 0 0-1.344.519l-6.328 5.74a1 1 0 0 0 0 1.481l6.328 5.741A2 2 0 0 0 10 19h10a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2z", "m12 9 6 6", "m18 9-6 6") }
    val Backup: ImageVector by lazy { mono("Backup", "M12 13v8", "M20 8v11a2 2 0 0 1-2 2h-2", "M4 8v11a2 2 0 0 0 2 2h2", "m9 16 3-3 3 3", "M3,3h18a1,1 0 0,1 1,1v3a1,1 0 0,1 -1,1h-18a1,1 0 0,1 -1,-1v-3a1,1 0 0,1 1,-1Z") }
    val BarChart: ImageVector by lazy { mono("BarChart", "M3 3v16a2 2 0 0 0 2 2h16", "M18 17V9", "M13 17V5", "M8 17v-3") }
    val BatteryAlert: ImageVector by lazy { mono("BatteryAlert", "M10 16h.01", "M10 8v4", "M14 6h2a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-2", "M22 14v-4", "M6 18H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h2") }
    val BatteryFull: ImageVector by lazy { mono("BatteryFull", "M10 10v4", "M14 10v4", "M22 14v-4", "M6 10v4", "M4,6h12a2,2 0 0,1 2,2v8a2,2 0 0,1 -2,2h-12a2,2 0 0,1 -2,-2v-8a2,2 0 0,1 2,-2Z") }
    val Block: ImageVector by lazy { mono("Block", "M4.929 4.929 19.07 19.071", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val Bolt: ImageVector by lazy { mono("Bolt", "M15.914 4a1.5 1.5 0 0 0-2.474-1.561l-9 9A1.5 1.5 0 0 0 5.5 14h4.002a.5.5 0 0 1 .471.666L8.086 20a1.5 1.5 0 0 0 2.475 1.56l9-9A1.5 1.5 0 0 0 18.5 10h-3.997a.5.5 0 0 1-.472-.667z") }
    val Book: ImageVector by lazy { mono("Book", "M4 19.5v-15A2.5 2.5 0 0 1 6.5 2H19a1 1 0 0 1 1 1v18a1 1 0 0 1-1 1H6.5a1 1 0 0 1 0-5H20") }
    val BrightnessAuto: ImageVector by lazy { mono("BrightnessAuto", "M12 3v1", "M12 20v1", "M3 12h1", "M20 12h1", "m18.364 5.636-.707.707", "m6.343 17.657-.707.707", "m5.636 5.636.707.707", "m17.657 17.657.707.707", "M8,12a4,4 0 1,0 8,0a4,4 0 1,0 -8,0") }
    val BrokenImage: ImageVector by lazy { mono("BrokenImage", "M10.41 10.41a2 2 0 1 1-2.83-2.83", "M3.59 3.59A2 2 0 0 0 3 5v14a2 2 0 0 0 2 2h14c.55 0 1.052-.22 1.41-.59", "M21 15V5a2 2 0 0 0-2-2H9", "M2,2 L22,22", "M13.5,13.5 L6,21", "M18,12 L21,15") }
    val Brush: ImageVector by lazy { mono("Brush", "m11 10 3 3", "M6.5 21A3.5 3.5 0 1 0 3 17.5a2.62 2.62 0 0 1-.708 1.792A1 1 0 0 0 3 21z", "M9.969 17.031 21.378 5.624a1 1 0 0 0-3.002-3.002L6.967 14.031") }
    val BugReport: ImageVector by lazy { mono("BugReport", "M12 20v-9", "M14 7a4 4 0 0 1 4 4v3a6 6 0 0 1-12 0v-3a4 4 0 0 1 4-4z", "M14.12 3.88 16 2", "M21 21a4 4 0 0 0-3.81-4", "M21 5a4 4 0 0 1-3.55 3.97", "M22 13h-4", "M3 21a4 4 0 0 1 3.81-4", "M3 5a4 4 0 0 0 3.55 3.97", "M6 13H2", "m8 2 1.88 1.88", "M9 7.13V6a3 3 0 1 1 6 0v1.13") }
    val Build: ImageVector by lazy { mono("Build", "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.106-3.105c.32-.322.863-.22.983.218a6 6 0 0 1-8.259 7.057l-7.91 7.91a1 1 0 0 1-2.999-3l7.91-7.91a6 6 0 0 1 7.057-8.259c.438.12.54.662.219.984z") }
    val Calculate: ImageVector by lazy { mono("Calculate", "M16 10h.01", "M12 10h.01", "M8 10h.01", "M12 14h.01", "M8 14h.01", "M12 18h.01", "M8 18h.01", "M6,2h12a2,2 0 0,1 2,2v16a2,2 0 0,1 -2,2h-12a2,2 0 0,1 -2,-2v-16a2,2 0 0,1 2,-2Z", "M8,6 L16,6", "M16,14 L16,18") }
    val CalendarMonth: ImageVector by lazy { mono("CalendarMonth", "M8 2v3", "M16 2v3", "M3 9h18", "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z") }
    val CameraAlt: ImageVector by lazy { mono("CameraAlt", "M13.997 4a2 2 0 0 1 1.76 1.05l.486.9A2 2 0 0 0 18.003 7H20a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2h1.997a2 2 0 0 0 1.759-1.048l.489-.904A2 2 0 0 1 10.004 4z", "M9,13a3,3 0 1,0 6,0a3,3 0 1,0 -6,0") }
    val Cancel: ImageVector by lazy { mono("Cancel", "m15 9-6 6", "m9 9 6 6", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val Chat: ImageVector by lazy { mono("Chat", "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z") }
    val ChatBubble: ImageVector by lazy { mono("ChatBubble", "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z") }
    val ChatBubbleOutline: ImageVector by lazy { mono("ChatBubbleOutline", "M2.992 16.342a2 2 0 0 1 .094 1.167l-1.065 3.29a1 1 0 0 0 1.236 1.168l3.413-.998a2 2 0 0 1 1.099.092 10 10 0 1 0-4.777-4.719") }
    // [UI-1211-paper-chat] CheckBox draws a ring, not a square box. Everywhere it
    // appears (model rows, group rows, storage, task lists) it pairs with the
    // circular RadioButtonUnchecked when nothing is chosen, so a square tick on
    // the chosen side read as two different controls. The name stays CheckBox
    // because forty call sites reference it.
    val CheckBox: ImageVector by lazy {
        mono("CheckBox", "m7.4 12.3 3.1 3.1 6.1-6.6", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0")
    }

    val CheckBoxOutlineBlank: ImageVector by lazy {
        mono("CheckBoxOutlineBlank", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0")
    }
    val ChevronRight: ImageVector by lazy { mono("ChevronRight", "m9 18 6-6-6-6") }
    val Circle: ImageVector by lazy { mono("Circle", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val Close: ImageVector by lazy { mono("Close", "M18 6 6 18", "m6 6 12 12") }
    val CloseFullscreen: ImageVector by lazy { mono("CloseFullscreen", "M8 3v3a2 2 0 0 1-2 2H3", "M21 8h-3a2 2 0 0 1-2-2V3", "M3 16h3a2 2 0 0 1 2 2v3", "M16 21v-3a2 2 0 0 1 2-2h3") }
    val Cloud: ImageVector by lazy { mono("Cloud", "M17.5 19H9a7 7 0 1 1 6.71-9h1.79a4.5 4.5 0 1 1 0 9") }
    val CloudDownload: ImageVector by lazy { mono("CloudDownload", "M12 21v-8", "M5 16.748A7 7 0 1 1 15.71 9h1.79a4.5 4.5 0 0 1 1.5 8.742", "m9 18 3 3 3-3") }
    val CloudUpload: ImageVector by lazy { mono("CloudUpload", "M12 13v8", "M5 16.75A7 7 0 1 1 15.71 9h1.79a4.5 4.5 0 0 1 1.5 8.742", "m9 16 3-3 3 3") }
    val Code: ImageVector by lazy { mono("Code", "m16 18 6-6-6-6", "m8 6-6 6 6 6") }
    val Compress: ImageVector by lazy { mono("Compress", "m15 15 6 6m-6-6v4.8m0-4.8h4.8", "M9 19.8V15m0 0H4.2M9 15l-6 6", "M15 4.2V9m0 0h4.8M15 9l6-6", "M9 4.2V9m0 0H4.2M9 9 3 3") }
    val Computer: ImageVector by lazy { mono("Computer", "M4,3h16a2,2 0 0,1 2,2v10a2,2 0 0,1 -2,2h-16a2,2 0 0,1 -2,-2v-10a2,2 0 0,1 2,-2Z", "M8,21 L16,21", "M12,17 L12,21") }
    // [perm-icons] Four glyphs the permission / background pages were missing.
    // Same 24 grid, 2.4 stroke and round caps as the rest of the set — they were
    // standing in for these with copy / group / map / expand arrows, which read
    // as verbs the rows do not perform.
    val Clipboard: ImageVector by lazy { mono("Clipboard", "M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2", "M9,2h6a1,1 0 0,1 1,1v2a1,1 0 0,1 -1,1h-6a1,1 0 0,1 -1,-1v-2a1,1 0 0,1 1,-1Z") }
    val Contacts: ImageVector by lazy { mono("Contacts", "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z", "M9.5,10.5a2.5,2.5 0 1,0 5,0a2.5,2.5 0 1,0 -5,0", "M7.5 16.5c.9-1.9 2.5-2.9 4.5-2.9s3.6 1 4.5 2.9") }
    val LocationOn: ImageVector by lazy { mono("LocationOn", "M20 10c0 4.993-5.539 10.193-7.399 11.799a1 1 0 0 1-1.202 0C9.539 20.193 4 14.993 4 10a8 8 0 0 1 16 0", "M9,10a3,3 0 1,0 6,0a3,3 0 1,0 -6,0") }
    val DynamicIsland: ImageVector by lazy { mono("DynamicIsland", "M6,2h12a2,2 0 0,1 2,2v16a2,2 0 0,1 -2,2h-12a2,2 0 0,1 -2,-2v-16a2,2 0 0,1 2,-2Z", "M9.5,5.6h5a1.6,1.6 0 0,1 1.6,1.6v0a1.6,1.6 0 0,1 -1.6,1.6h-5a1.6,1.6 0 0,1 -1.6,-1.6v0a1.6,1.6 0 0,1 1.6,-1.6Z") }
    // [perm-icons] "package" and "permission" were standing on the app grid and
    // a padlock — a launcher and a padlock say "apps" and "locked", not "list a
    // package's data" and "grant or revoke a runtime grant". A box and a key are
    // the objects those two capabilities actually move.
    val Package: ImageVector by lazy { mono("Package", "M11 21.73a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73z", "M12 22V12", "m7.5 4.27 9 5.15", "m3.3 7 8.7 5 8.7-5") }
    val Key: ImageVector by lazy { mono("Key", "M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z", "M16.5,7.5a0.5,0.5 0 1,0 1,0a0.5,0.5 0 1,0 -1,0") }
    // [perm-icons-2] Picked from the candidate sheet: "boxes" for package (two
    // crates — it lists every package, not one), "badge-check" for permission
    // (a grant that has been handed out), "panels-top-left" for activity (a
    // window with a title bar and a side column, which is what an Android
    // Activity looks like).
    val Boxes: ImageVector by lazy { mono("Boxes", "M2.97 12.92A2 2 0 0 0 2 14.63v3.24a2 2 0 0 0 .97 1.71l3 1.8a2 2 0 0 0 2.06 0L12 19v-5.5l-5-3z", "m7 16.5-4.74-2.85", "m7 16.5 5-3", "M7 16.5v5.17", "M12 13.5V19l3.97 2.38a2 2 0 0 0 2.06 0l3-1.8a2 2 0 0 0 .97-1.71v-3.24a2 2 0 0 0-.97-1.71L17 10.5z", "m17 16.5-5-3", "m17 16.5 4.74-2.85", "M17 16.5v5.17", "M7.97 4.42A2 2 0 0 0 7 6.13v4.37l5 3 5-3V6.13a2 2 0 0 0-.97-1.71l-3-1.8a2 2 0 0 0-2.06 0z", "M12 8 7.26 5.15", "m12 8 4.74-2.85", "M12 13.5V8") }
    val BadgeCheck: ImageVector by lazy { mono("BadgeCheck", "M3.85 8.62a4 4 0 0 1 4.78-4.77 4 4 0 0 1 6.74 0 4 4 0 0 1 4.78 4.78 4 4 0 0 1 0 6.74 4 4 0 0 1-4.77 4.78 4 4 0 0 1-6.75 0 4 4 0 0 1-4.78-4.77 4 4 0 0 1 0-6.76", "m16 9-5.5 5.5L8 12") }
    val PanelsTopLeft: ImageVector by lazy { mono("PanelsTopLeft", "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z", "M3 9h18", "M9 21V9") }
    val ContentCopy: ImageVector by lazy { mono("ContentCopy", "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2", "M10,8h10a2,2 0 0,1 2,2v10a2,2 0 0,1 -2,2h-10a2,2 0 0,1 -2,-2v-10a2,2 0 0,1 2,-2Z") }
    val CreateNewFolder: ImageVector by lazy { mono("CreateNewFolder", "M12 10v6", "M9 13h6", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z") }
    val DarkMode: ImageVector by lazy { mono("DarkMode", "M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401") }
    val Dashboard: ImageVector by lazy { mono("Dashboard", "M4,3h5a1,1 0 0,1 1,1v7a1,1 0 0,1 -1,1h-5a1,1 0 0,1 -1,-1v-7a1,1 0 0,1 1,-1Z", "M15,3h5a1,1 0 0,1 1,1v3a1,1 0 0,1 -1,1h-5a1,1 0 0,1 -1,-1v-3a1,1 0 0,1 1,-1Z", "M15,12h5a1,1 0 0,1 1,1v7a1,1 0 0,1 -1,1h-5a1,1 0 0,1 -1,-1v-7a1,1 0 0,1 1,-1Z", "M4,16h5a1,1 0 0,1 1,1v3a1,1 0 0,1 -1,1h-5a1,1 0 0,1 -1,-1v-3a1,1 0 0,1 1,-1Z") }
    val Delete: ImageVector by lazy { mono("Delete", "M10 11v6", "M14 11v6", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6", "M3 6h18", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2") }
    val DeleteSweep: ImageVector by lazy { mono("DeleteSweep", "M10 11v6", "M14 11v6", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6", "M3 6h18", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2") }
    val Description: ImageVector by lazy { mono("Description", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5", "M10 9H8", "M16 13H8", "M16 17H8") }
    val DesktopWindows: ImageVector by lazy { mono("DesktopWindows", "M4,3h16a2,2 0 0,1 2,2v10a2,2 0 0,1 -2,2h-16a2,2 0 0,1 -2,-2v-10a2,2 0 0,1 2,-2Z", "M8,21 L16,21", "M12,17 L12,21") }
    val Diamond: ImageVector by lazy { mono("Diamond", "M2.7 10.3a2.41 2.41 0 0 0 0 3.41l7.59 7.59a2.41 2.41 0 0 0 3.41 0l7.59-7.59a2.41 2.41 0 0 0 0-3.41L13.7 2.71a2.41 2.41 0 0 0-3.41 0Z") }
    val Dns: ImageVector by lazy { mono("Dns", "M4,2h16a2,2 0 0,1 2,2v4a2,2 0 0,1 -2,2h-16a2,2 0 0,1 -2,-2v-4a2,2 0 0,1 2,-2Z", "M4,14h16a2,2 0 0,1 2,2v4a2,2 0 0,1 -2,2h-16a2,2 0 0,1 -2,-2v-4a2,2 0 0,1 2,-2Z", "M6,6 L6.01,6", "M6,18 L6.01,18") }
    val Download: ImageVector by lazy { mono("Download", "M12 15V3", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "m7 10 5 5 5-5") }
    val DragHandle: ImageVector by lazy { mono("DragHandle", "M11,9a1,1 0 1,0 2,0a1,1 0 1,0 -2,0", "M18,9a1,1 0 1,0 2,0a1,1 0 1,0 -2,0", "M4,9a1,1 0 1,0 2,0a1,1 0 1,0 -2,0", "M11,15a1,1 0 1,0 2,0a1,1 0 1,0 -2,0", "M18,15a1,1 0 1,0 2,0a1,1 0 1,0 -2,0", "M4,15a1,1 0 1,0 2,0a1,1 0 1,0 -2,0") }
    val DriveFileMove: ImageVector by lazy { mono("DriveFileMove", "M2 13h8", "M2 9V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-1", "m7 16 3-3-3-3") }
    val Edit: ImageVector by lazy { mono("Edit", "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z", "m15 5 4 4") }
    // [icon-dedupe] Was a byte-for-byte copy of Notes (same six paths, so two
    // names drew one glyph). Now Lucide's file-pen — a sheet with a pen writing
    // into it — which is what every caller means: file_edit in tool chips, the
    // "write" starter, the launcher badge. Notes keeps notebook-pen (ticks down
    // the spine) for the 写作 category.
    val EditNote: ImageVector by lazy { mono("EditNote", "M12.659 22H18a2 2 0 0 0 2-2V8a2.4 2.4 0 0 0-.706-1.706l-3.588-3.588A2.4 2.4 0 0 0 14 2H6a2 2 0 0 0-2 2v9.34", "M14 2v5a1 1 0 0 0 1 1h5", "M10.378 12.622a1 1 0 0 1 3 3.003L8.36 20.637a2 2 0 0 1-.854.506l-2.867.837a.5.5 0 0 1-.62-.62l.836-2.869a2 2 0 0 1 .506-.853z") }
    val Eject: ImageVector by lazy { mono("Eject", "M4 13a1 1 0 0 1-.72-1.695l7.257-7.668a2 2 0 0 1 2.926 0l7.256 7.668A1 1 0 0 1 20 13z", "M4,17h16a1,1 0 0,1 1,1v2a1,1 0 0,1 -1,1h-16a1,1 0 0,1 -1,-1v-2a1,1 0 0,1 1,-1Z") }
    val Email: ImageVector by lazy { mono("Email", "m22 7-8.991 5.727a2 2 0 0 1-2.009 0L2 7", "M4,4h16a2,2 0 0,1 2,2v12a2,2 0 0,1 -2,2h-16a2,2 0 0,1 -2,-2v-12a2,2 0 0,1 2,-2Z") }
    val Error: ImageVector by lazy { mono("Error", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0", "M12,8 L12,12", "M12,16 L12.01,16") }
    val ErrorOutline: ImageVector by lazy { mono("ErrorOutline", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0", "M12,8 L12,12", "M12,16 L12.01,16") }
    val EventBusy: ImageVector by lazy { mono("EventBusy", "M8 2v3", "M16 2v3", "M3 9h18", "m14 13-4 4", "m10 13 4 4", "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z") }
    val ExpandMore: ImageVector by lazy { mono("ExpandMore", "m6 9 6 6 6-6") }
    val Extension: ImageVector by lazy { mono("Extension", "M15.39 4.39a1 1 0 0 0 1.68-.474 2.5 2.5 0 1 1 3.014 3.015 1 1 0 0 0-.474 1.68l1.683 1.682a2.414 2.414 0 0 1 0 3.414L19.61 15.39a1 1 0 0 1-1.68-.474 2.5 2.5 0 1 0-3.014 3.015 1 1 0 0 1 .474 1.68l-1.683 1.682a2.414 2.414 0 0 1-3.414 0L8.61 19.61a1 1 0 0 0-1.68.474 2.5 2.5 0 1 1-3.014-3.015 1 1 0 0 0 .474-1.68l-1.683-1.682a2.414 2.414 0 0 1 0-3.414L4.39 8.61a1 1 0 0 1 1.68.474 2.5 2.5 0 1 0 3.014-3.015 1 1 0 0 1-.474-1.68l1.683-1.682a2.414 2.414 0 0 1 3.414 0z") }
    val Favorite: ImageVector by lazy { mono("Favorite", "M2 9.5a5.5 5.5 0 0 1 9.591-3.676.56.56 0 0 0 .818 0A5.49 5.49 0 0 1 22 9.5c0 2.29-1.5 4-3 5.5l-5.492 5.313a2 2 0 0 1-3 .019L5 15c-1.5-1.5-3-3.2-3-5.5") }
    val Feedback: ImageVector by lazy { mono("Feedback", "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z") }
    val FileDownload: ImageVector by lazy { mono("FileDownload", "M12 15V3", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "m7 10 5 5 5-5") }
    val FlashOn: ImageVector by lazy { mono("FlashOn", "M15.914 4a1.5 1.5 0 0 0-2.474-1.561l-9 9A1.5 1.5 0 0 0 5.5 14h4.002a.5.5 0 0 1 .471.666L8.086 20a1.5 1.5 0 0 0 2.475 1.56l9-9A1.5 1.5 0 0 0 18.5 10h-3.997a.5.5 0 0 1-.472-.667z") }
    val Folder: ImageVector by lazy { mono("Folder", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z") }
    val FolderOff: ImageVector by lazy { mono("FolderOff", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z", "m9.5 10.5 5 5", "m14.5 10.5-5 5") }
    val FolderShared: ImageVector by lazy { mono("FolderShared", "M2 9.35V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h7", "m8 16 3-3-3-3") }
    val FolderZip: ImageVector by lazy { mono("FolderZip", "M20.9 19.8A2 2 0 0 0 22 18V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h5.1", "M15 11v-1", "M15 17v-2", "M13,19a2,2 0 1,0 4,0a2,2 0 1,0 -4,0") }
    val FormatSize: ImageVector by lazy { mono("FormatSize", "M12 4v16", "M4 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v2", "M9 20h6") }
    val Forum: ImageVector by lazy { mono("Forum", "M16 10a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 14.286V4a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z", "M20 9a2 2 0 0 1 2 2v10.286a.71.71 0 0 1-1.212.502l-2.202-2.202A2 2 0 0 0 17.172 19H10a2 2 0 0 1-2-2v-1") }
    val FrontHand: ImageVector by lazy { mono("FrontHand", "M18 11V6a2 2 0 0 0-2-2 2 2 0 0 0-2 2", "M14 10V4a2 2 0 0 0-2-2 2 2 0 0 0-2 2v2", "M10 10.5V6a2 2 0 0 0-2-2 2 2 0 0 0-2 2v8", "M18 8a2 2 0 1 1 4 0v6a8 8 0 0 1-8 8h-2c-2.8 0-4.5-.86-5.99-2.34l-3.6-3.6a2 2 0 0 1 2.83-2.82L7 15") }
    val Fullscreen: ImageVector by lazy { mono("Fullscreen", "M8 3H5a2 2 0 0 0-2 2v3", "M21 8V5a2 2 0 0 0-2-2h-3", "M3 16v3a2 2 0 0 0 2 2h3", "M16 21h3a2 2 0 0 0 2-2v-3") }
    val FullscreenExit: ImageVector by lazy { mono("FullscreenExit", "M8 3v3a2 2 0 0 1-2 2H3", "M21 8h-3a2 2 0 0 1-2-2V3", "M3 16h3a2 2 0 0 1 2 2v3", "M16 21v-3a2 2 0 0 1 2-2h3") }
    val GraphicEq: ImageVector by lazy { mono("GraphicEq", "M2 10v3", "M6 6v11", "M10 3v18", "M14 8v7", "M18 5v13", "M22 10v3") }
    val GridView: ImageVector by lazy { mono("GridView", "M3 9h18", "M3 15h18", "M9 3v18", "M15 3v18", "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z") }
    val Group: ImageVector by lazy { mono("Group", "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2", "M16 3.128a4 4 0 0 1 0 7.744", "M22 21v-2a4 4 0 0 0-3-3.87", "M5,7a4,4 0 1,0 8,0a4,4 0 1,0 -8,0") }
    val Groups: ImageVector by lazy { mono("Groups", "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2", "M16 3.128a4 4 0 0 1 0 7.744", "M22 21v-2a4 4 0 0 0-3-3.87", "M5,7a4,4 0 1,0 8,0a4,4 0 1,0 -8,0") }
    val Handyman: ImageVector by lazy { mono("Handyman", "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.106-3.105c.32-.322.863-.22.983.218a6 6 0 0 1-8.259 7.057l-7.91 7.91a1 1 0 0 1-2.999-3l7.91-7.91a6 6 0 0 1 7.057-8.259c.438.12.54.662.219.984z") }
    val Height: ImageVector by lazy { mono("Height", "M12 2v20", "m8 18 4 4 4-4", "m8 6 4-4 4 4") }
    val HelpOutline: ImageVector by lazy { mono("HelpOutline", "M9 9.5a3 2.5 0 0 1 6 0c0 2-2 2-3 3.5", "M12 17h.01", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val History: ImageVector by lazy { mono("History", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5", "M12 7v5l4 2") }
    val Home: ImageVector by lazy { mono("Home", "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8", "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z") }
    val HourglassEmpty: ImageVector by lazy { mono("HourglassEmpty", "M5 22h14", "M5 2h14", "M17 22v-4.172a2 2 0 0 0-.586-1.414L12 12l-4.414 4.414A2 2 0 0 0 7 17.828V22", "M7 2v4.172a2 2 0 0 0 .586 1.414L12 12l4.414-4.414A2 2 0 0 0 17 6.172V2") }
    val Hub: ImageVector by lazy { mono("Hub", "M5 16v-3a1 1 0 0 1 1-1h12a1 1 0 0 1 1 1v3", "M12 12V8", "M17,16h4a1,1 0 0,1 1,1v4a1,1 0 0,1 -1,1h-4a1,1 0 0,1 -1,-1v-4a1,1 0 0,1 1,-1Z", "M3,16h4a1,1 0 0,1 1,1v4a1,1 0 0,1 -1,1h-4a1,1 0 0,1 -1,-1v-4a1,1 0 0,1 1,-1Z", "M10,2h4a1,1 0 0,1 1,1v4a1,1 0 0,1 -1,1h-4a1,1 0 0,1 -1,-1v-4a1,1 0 0,1 1,-1Z") }
    val Image: ImageVector by lazy { mono("Image", "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21", "M7,9a2,2 0 1,0 4,0a2,2 0 1,0 -4,0", "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z") }
    val Info: ImageVector by lazy { mono("Info", "M12 16v-4", "M12 8h.01", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val InsertDriveFile: ImageVector by lazy { mono("InsertDriveFile", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5") }
    val Insights: ImageVector by lazy { mono("Insights", "M3 3v16a2 2 0 0 0 2 2h16", "m19 9-5 5-4-4-3 3") }
    val Inventory2: ImageVector by lazy { mono("Inventory2", "M11 21.73a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73z", "M12 22V12", "m7.5 4.27 9 5.15", "M3.29, L7, L12, L12, L20.71, L7,") }
    val IosShare: ImageVector by lazy { mono("IosShare", "M12 2v13", "m16 6-4-4-4 4", "M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8") }
    val Javascript: ImageVector by lazy { mono("Javascript", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5", "M10 12.5 8 15l2 2.5", "m14 12.5 2 2.5-2 2.5") }
    val Keyboard: ImageVector by lazy { mono("Keyboard", "M10 8h.01", "M12 12h.01", "M14 8h.01", "M16 12h.01", "M18 8h.01", "M6 8h.01", "M7 16h10", "M8 12h.01", "M4,4h16a2,2 0 0,1 2,2v12a2,2 0 0,1 -2,2h-16a2,2 0 0,1 -2,-2v-12a2,2 0 0,1 2,-2Z") }
    val KeyboardArrowDown: ImageVector by lazy { mono("KeyboardArrowDown", "m6 9 6 6 6-6") }
    val KeyboardArrowRight: ImageVector by lazy { mono("KeyboardArrowRight", "m9 18 6-6-6-6") }
    val KeyboardArrowUp: ImageVector by lazy { mono("KeyboardArrowUp", "m18 15-6-6-6 6") }
    val KeyboardHide: ImageVector by lazy { mono("KeyboardHide", "M10 8h.01", "M12 12h.01", "M14 8h.01", "M16 12h.01", "M18 8h.01", "M6 8h.01", "M7 16h10", "M8 12h.01", "M4,4h16a2,2 0 0,1 2,2v12a2,2 0 0,1 -2,2h-16a2,2 0 0,1 -2,-2v-12a2,2 0 0,1 2,-2Z") }
    val KeyboardReturn: ImageVector by lazy { mono("KeyboardReturn", "M20 4v7a4 4 0 0 1-4 4H4", "m9 10-5 5 5 5") }
    val KeyboardTab: ImageVector by lazy { mono("KeyboardTab", "M5 12h14", "m12 5 7 7-7 7") }
    val Lan: ImageVector by lazy { mono("Lan", "M5 16v-3a1 1 0 0 1 1-1h12a1 1 0 0 1 1 1v3", "M12 12V8", "M17,16h4a1,1 0 0,1 1,1v4a1,1 0 0,1 -1,1h-4a1,1 0 0,1 -1,-1v-4a1,1 0 0,1 1,-1Z", "M3,16h4a1,1 0 0,1 1,1v4a1,1 0 0,1 -1,1h-4a1,1 0 0,1 -1,-1v-4a1,1 0 0,1 1,-1Z", "M10,2h4a1,1 0 0,1 1,1v4a1,1 0 0,1 -1,1h-4a1,1 0 0,1 -1,-1v-4a1,1 0 0,1 1,-1Z") }
    val Language: ImageVector by lazy { mono("Language", "m5 8 6 6", "m4 14 6-6 2-3", "M2 5h12", "M7 2h1", "m22 22-5-10-5 10", "M14 18h6") }
    val Launch: ImageVector by lazy { mono("Launch", "M15 3h6v6", "M10 14 21 3", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6") }
    val Layers: ImageVector by lazy { mono("Layers", "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z", "M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12", "M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17") }
    // [thinking-rules-builtin] 内置规则组用的「叠层」：三片同宽的菱形板，上片
    // 完整、下两片只留前缘——说的是「这些规则垫在你自己的规则下面」，不是
    // 「已加密」。之前这里用的是 [Lock]，16dp 下锁体几乎是一块实心，比同一页
    // 的线条图标重一个量级。
    //
    // 与 [Layers] 分开而不是复用它：Material 那版是曲面、横向铺到 2..22，缩到
    // 16dp 会糊成一团；这版收在 3.6..20.4，也给模型分组页留着自己的那枚。
    val LayersStack: ImageVector by lazy {
        mono(
            "LayersStack",
            "M12 3.4l8.4 4.2L12 11.8 3.6 7.6z",
            "M3.6 12.2l8.4 4.2 8.4-4.2",
            "M3.6 16.8l8.4 4.2 8.4-4.2",
        )
    }
    val Lightbulb: ImageVector by lazy { mono("Lightbulb", "M15 14c.2-1 .7-1.7 1.5-2.5 1-.9 1.5-2.2 1.5-3.5A6 6 0 0 0 6 8c0 1 .2 2.2 1.5 3.5.7.7 1.3 1.5 1.5 2.5", "M9 18h6", "M10 22h4") }
    /** 液态玻璃：双层交叠圆角玻璃板与斜向高光折射纹，专用于 iOS 26 Liquid Glass 配置入口。 */
    val LiquidGlass: ImageVector by lazy {
        mono(
            "LiquidGlass",
            "M8 6V5a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2h-1",
            "M3 10a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
            "M6.5 15.5l4.5-4.5",
            "M9.5 17.5l3-3",
        )
    }
    // [T-paper-thinking-icons] 思考档位：一个「表盘」家族，档位就是指针停的位置。
    // 同一个灯泡配四个标签等于四行都没有图标；四套比喻（羽毛/灯泡/大脑/钻石）
    // 又会读成四件不相干的事。表盘是这四行唯一的公有主语——它们本来就是一个
    // 可调的强度旋钮，所以画成旋钮：轴心落在 (12,17.5)、半径 9 的半弧铺满 24 格，
    // 指针 6.4 长，从 165°（贴左）抬到 120°、90°（垂直）、60°（过顶）。
    // 针尖离弧留 2.6 格：8 格长的针尖只离弧 1 格时，120° 那档会贴住弧的左肩，
    // 读成「弧上多了个折角」而不是一根针。轴心也不画点——22dp 下 2.4 的点会糊
    // 成墨疙瘩。
    // Off 不参与这个家族，用 Block（禁止符）单独表示「关掉」。
    private const val THINKING_DIAL_ARC = "M3 17a9 9 0 0 1 18 0"
    val ThinkingLow: ImageVector by lazy {
        mono("ThinkingLow", THINKING_DIAL_ARC, "M12 17.5 5.8 15.8")
    }
    val ThinkingMedium: ImageVector by lazy {
        mono("ThinkingMedium", THINKING_DIAL_ARC, "M12 17.5 8.8 12")
    }
    val ThinkingHigh: ImageVector by lazy {
        mono("ThinkingHigh", THINKING_DIAL_ARC, "M12 17.5V11.1")
    }
    // MAX / ULTRA: the needle tips past vertical — the dial's one step beyond
    // "full", the same way a real knob can be turned past its detent.
    val ThinkingUltra: ImageVector by lazy {
        mono("ThinkingUltra", THINKING_DIAL_ARC, "M12 17.5 15.2 12")
    }
    val LightMode: ImageVector by lazy { mono("LightMode", "M12 2v2", "M12 20v2", "m4.93 4.93 1.41 1.41", "m17.66 17.66 1.41 1.41", "M2 12h2", "M20 12h2", "m6.34 17.66-1.41 1.41", "m19.07 4.93-1.41 1.41", "M8,12a4,4 0 1,0 8,0a4,4 0 1,0 -8,0") }
    val Link: ImageVector by lazy { mono("Link", "m11 6 1.5-1.5a5 5 0 0 1 8.415 3.51A5 5 0 0 1 19.5 11.5L18 13", "m13 18-1.5 1.5a5 5 0 0 1-8.415-3.51A5 5 0 0 1 4.5 12.5L6 11", "m9 15 6-6") }
    val List: ImageVector by lazy { mono("List", "M3 5h.01", "M3 12h.01", "M3 19h.01", "M8 5h13", "M8 12h13", "M8 19h13") }
    // [T-add-provider-redesign] 「票券」——API Key 这类「一串字符换一个访问凭证」的
    // 场景用它，刻意避开钥匙与锁：钥匙会读成「密码/开锁」，锁会读成「加密状态」，
    // 这里要表达的是「凭这张票进场」。竖线是可撕的存根，圆点是券面标记。
    val Ticket: ImageVector by lazy {
        mono(
            "Ticket",
            "M5,6.5h14a2,2 0 0,1 2,2v7a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-7a2,2 0 0,1 2,-2Z",
            "M15.6 7v10",
            "M8,12a1.5,1.5 0 1,0 3,0a1.5,1.5 0 1,0 -3,0",
        )
    }
    val Lock: ImageVector by lazy { mono("Lock", "M7 11V7a5 5 0 0 1 10 0v4", "M5,11h14a2,2 0 0,1 2,2v7a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-7a2,2 0 0,1 2,-2Z") }
    val LockOpen: ImageVector by lazy { mono("LockOpen", "M7 11V7a5 5 0 0 1 9.9-1", "M5,11h14a2,2 0 0,1 2,2v7a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-7a2,2 0 0,1 2,-2Z") }
    val Loop: ImageVector by lazy { mono("Loop", "m17 2 4 4-4 4", "M3 11v-1a4 4 0 0 1 4-4h14", "m7 22-4-4 4-4", "M21 13v1a4 4 0 0 1-4 4H3") }
    val Map: ImageVector by lazy { mono("Map", "M14.106 5.553a2 2 0 0 0 1.788 0l3.659-1.83A1 1 0 0 1 21 4.619v12.764a1 1 0 0 1-.553.894l-4.553 2.277a2 2 0 0 1-1.788 0l-4.212-2.106a2 2 0 0 0-1.788 0l-3.659 1.83A1 1 0 0 1 3 19.381V6.618a1 1 0 0 1 .553-.894l4.553-2.277a2 2 0 0 1 1.788 0z", "M15 5.764v15", "M9 3.236v15") }
    val HexagonCore: ImageVector by lazy { mono("HexagonCore", "M12 3.6 19.1 7.7v8.6L12 20.4 4.9 16.3V7.7L12 3.6Z", "M12,15.2a3.2,3.2 0 1,0 0,-6.4a3.2,3.2 0 1,0 0,6.4") }
    val Feather: ImageVector by lazy { mono("Feather", "M12.67 19a2 2 0 0 0 1.416-.588l6.154-6.172a6 6 0 0 0-8.49-8.49L5.586 9.914A2 2 0 0 0 5 11.328V18a1 1 0 0 0 1 1z", "M16 8 2 22", "M17.5 15H9") }
    val Memory: ImageVector by lazy { mono("Memory", "M12 12v-2", "M12 18v-2", "M16 12v-2", "M16 18v-2", "M2 11h1.5", "M20 18v-2", "M20.5 11H22", "M4 18v-2", "M8 12v-2", "M8 18v-2", "M4,6h16a2,2 0 0,1 2,2v6a2,2 0 0,1 -2,2h-16a2,2 0 0,1 -2,-2v-6a2,2 0 0,1 2,-2Z") }
    val Menu: ImageVector by lazy { mono("Menu", "M4 5h16", "M4 12h16", "M4 19h16") }
    val Mic: ImageVector by lazy { mono("Mic", "M12 19v3", "M19 10v2a7 7 0 0 1-14 0v-2", "M12,2h0a3,3 0 0,1 3,3v7a3,3 0 0,1 -3,3h0a3,3 0 0,1 -3,-3v-7a3,3 0 0,1 3,-3Z") }
    val MoreHoriz: ImageVector by lazy { mono("MoreHoriz", "M11,12a1,1 0 1,0 2,0a1,1 0 1,0 -2,0", "M18,12a1,1 0 1,0 2,0a1,1 0 1,0 -2,0", "M4,12a1,1 0 1,0 2,0a1,1 0 1,0 -2,0") }
    val MoreVert: ImageVector by lazy { mono("MoreVert", "M11,12a1,1 0 1,0 2,0a1,1 0 1,0 -2,0", "M11,5a1,1 0 1,0 2,0a1,1 0 1,0 -2,0", "M11,19a1,1 0 1,0 2,0a1,1 0 1,0 -2,0") }
    val Movie: ImageVector by lazy { mono("Movie", "M7 3v18", "M3 7.5h4", "M3 12h18", "M3 16.5h4", "M17 3v18", "M17 7.5h4", "M17 16.5h4", "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z") }
    val MovieCreation: ImageVector by lazy { mono("MovieCreation", "m12.296 3.464 3.02 3.956", "M20.2 6 3 11l-.9-2.4c-.3-1.1.3-2.2 1.3-2.5l13.5-4c1.1-.3 2.2.3 2.5 1.3z", "M3 11h18v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "m6.18 5.276 3.1 3.899") }
    val MusicNote: ImageVector by lazy { mono("MusicNote", "M21 16V3a1 1 0 0 0-1.28-.96l-10 2.917a1 1 0 0 0-.72.96V19", "M15,16a3,3 0 1,0 6,0a3,3 0 1,0 -6,0", "M3,19a3,3 0 1,0 6,0a3,3 0 1,0 -6,0") }
    val MyLocation: ImageVector by lazy { mono("MyLocation", "M5,12a7,7 0 1,0 14,0a7,7 0 1,0 -14,0", "M9,12a3,3 0 1,0 6,0a3,3 0 1,0 -6,0", "M2,12 L5,12", "M19,12 L22,12", "M12,2 L12,5", "M12,19 L12,22") }
    val NorthWest: ImageVector by lazy { mono("NorthWest", "M7 17V7h10", "M17 17 7 7") }
    val NoteAdd: ImageVector by lazy { mono("NoteAdd", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5", "M9 15h6", "M12 18v-6") }
    val Notes: ImageVector by lazy { mono("Notes", "M13.4 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-7.4", "M2 6h4", "M2 10h4", "M2 14h4", "M2 18h4", "M21.378 5.626a1 1 0 1 0-3.004-3.004l-5.01 5.012a2 2 0 0 0-.506.854l-.837 2.87a.5.5 0 0 0 .62.62l2.87-.837a2 2 0 0 0 .854-.506z") }
    val Notifications: ImageVector by lazy { mono("Notifications", "M10.268 21a2 2 0 0 0 3.464 0", "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326") }
    val NotificationsActive: ImageVector by lazy { mono("NotificationsActive", "M10.268 21a2 2 0 0 0 3.464 0", "M22 8c0-2.3-.8-4.3-2-6", "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326", "M4 2C2.8 3.7 2 5.7 2 8") }
    val OpenInBrowser: ImageVector by lazy { mono("OpenInBrowser", "M15 3h6v6", "M10 14 21 3", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6") }
    val OpenInNew: ImageVector by lazy { mono("OpenInNew", "M15 3h6v6", "M10 14 21 3", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6") }
    val Palette: ImageVector by lazy { mono("Palette", "M12 22a1 1 0 0 1 0-20 10 9 0 0 1 10 9 5 5 0 0 1-5 5h-2.25a1.75 1.75 0 0 0-1.4 2.8l.3.4a1.75 1.75 0 0 1-1.4 2.8z", "M13,6.5a0.5,0.5 0 1,0 1,0a0.5,0.5 0 1,0 -1,0", "M17,10.5a0.5,0.5 0 1,0 1,0a0.5,0.5 0 1,0 -1,0", "M6,12.5a0.5,0.5 0 1,0 1,0a0.5,0.5 0 1,0 -1,0", "M8,7.5a0.5,0.5 0 1,0 1,0a0.5,0.5 0 1,0 -1,0") }
    val Pause: ImageVector by lazy { mono("Pause", "M15,3h3a1,1 0 0,1 1,1v16a1,1 0 0,1 -1,1h-3a1,1 0 0,1 -1,-1v-16a1,1 0 0,1 1,-1Z", "M6,3h3a1,1 0 0,1 1,1v16a1,1 0 0,1 -1,1h-3a1,1 0 0,1 -1,-1v-16a1,1 0 0,1 1,-1Z") }
    val PauseCircle: ImageVector by lazy { mono("PauseCircle", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0", "M10,15 L10,9", "M14,15 L14,9") }
    val Payments: ImageVector by lazy { mono("Payments", "M6 14h2", "M4,5h16a2,2 0 0,1 2,2v10a2,2 0 0,1 -2,2h-16a2,2 0 0,1 -2,-2v-10a2,2 0 0,1 2,-2Z", "M2,10 L22,10") }
    val Person: ImageVector by lazy { mono("Person", "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2", "M8,7a4,4 0 1,0 8,0a4,4 0 1,0 -8,0") }
    val PhoneAndroid: ImageVector by lazy { mono("PhoneAndroid", "M12 18h.01", "M8,2h8a2,2 0 0,1 2,2v16a2,2 0 0,1 -2,2h-8a2,2 0 0,1 -2,-2v-16a2,2 0 0,1 2,-2Z") }
    val PhotoLibrary: ImageVector by lazy { mono("PhotoLibrary", "m22 11-1.296-1.296a2.4 2.4 0 0 0-3.408 0L11 16", "M4 8a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2", "M12,7a1,1 0 1,0 2,0a1,1 0 1,0 -2,0", "M10,2h10a2,2 0 0,1 2,2v10a2,2 0 0,1 -2,2h-10a2,2 0 0,1 -2,-2v-10a2,2 0 0,1 2,-2Z") }
    val PictureAsPdf: ImageVector by lazy { mono("PictureAsPdf", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5") }
    val PlayArrow: ImageVector by lazy { mono("PlayArrow", "M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z") }
    val PlayCircleFilled: ImageVector by lazy { mono("PlayCircleFilled", "M9 9.003a1 1 0 0 1 1.517-.859l4.997 2.997a1 1 0 0 1 0 1.718l-4.997 2.997A1 1 0 0 1 9 14.996z", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val Print: ImageVector by lazy { mono("Print", "M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2", "M6 9V3a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v6", "M7,14h10a1,1 0 0,1 1,1v6a1,1 0 0,1 -1,1h-10a1,1 0 0,1 -1,-1v-6a1,1 0 0,1 1,-1Z") }
    val PriorityHigh: ImageVector by lazy { mono("PriorityHigh", "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3", "M12 9v4", "M12 17h.01") }
    val Psychology: ImageVector by lazy { mono("Psychology", "M12 18V5", "M15 13a4.17 4.17 0 0 1-3-4 4.17 4.17 0 0 1-3 4", "M17.707 6.294A3 3 0 1 0 12 5a3 3 0 1 0-5.707 1.294", "M17.996 5.125a4 4 0 0 1 2.526 5.77", "M18 18a4 4 0 0 0 2-7.465", "M19.967 17.482a4 4 0 1 1-7.967.517 4 4 0 1 1-7.967-.517", "M6 18a4 4 0 0 1-2-7.465", "M6.004 5.125a4 4 0 0 0-2.526 5.77") }
    val Public: ImageVector by lazy { mono("Public", "M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20", "M2 12h20", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val PushPin: ImageVector by lazy { mono("PushPin", "M12 17v5", "M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z") }
    val QuestionMark: ImageVector by lazy { mono("QuestionMark", "M9 9.5a3 2.5 0 0 1 6 0c0 2-2 2-3 3.5", "M12 17h.01", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val RadioButtonChecked: ImageVector by lazy { mono("RadioButtonChecked", "M11,12a1,1 0 1,0 2,0a1,1 0 1,0 -2,0", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val RadioButtonUnchecked: ImageVector by lazy { mono("RadioButtonUnchecked", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val RecordVoiceOver: ImageVector by lazy { mono("RecordVoiceOver", "M2 10v3", "M6 6v11", "M10 3v18", "M14 8v7", "M18 5v13", "M22 10v3") }
    val Refresh: ImageVector by lazy { mono("Refresh", "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8", "M21 3v5h-5", "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16", "M8 16H3v5") }
    val RemoveCircle: ImageVector by lazy { mono("RemoveCircle", "M8 12h8", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val RestartAlt: ImageVector by lazy { mono("RestartAlt", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5") }
    val Restore: ImageVector by lazy { mono("Restore", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5", "M12 7v5l4 2") }
    val Router: ImageVector by lazy { mono("Router", "M6.01 18H6", "M10.01 18H10", "M15 10v4", "M17.84 7.17a4 4 0 0 0-5.66 0", "M20.66 4.34a8 8 0 0 0-11.31 0", "M4,14h16a2,2 0 0,1 2,2v4a2,2 0 0,1 -2,2h-16a2,2 0 0,1 -2,-2v-4a2,2 0 0,1 2,-2Z") }
    val Schedule: ImageVector by lazy { mono("Schedule", "M12 6v6l4 2", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val Science: ImageVector by lazy { mono("Science", "M14 2v6a2 2 0 0 0 .245.96l5.51 10.08A2 2 0 0 1 18 22H6a2 2 0 0 1-1.755-2.96l5.51-10.08A2 2 0 0 0 10 8V2", "M6.453 15h11.094", "M8.5 2h7") }
    val ScreenLockPortrait: ImageVector by lazy { mono("ScreenLockPortrait", "M12 18h.01", "M8,2h8a2,2 0 0,1 2,2v16a2,2 0 0,1 -2,2h-8a2,2 0 0,1 -2,-2v-16a2,2 0 0,1 2,-2Z") }
    val Search: ImageVector by lazy { mono("Search", "m21 21-4.34-4.34", "M3,11a8,8 0 1,0 16,0a8,8 0 1,0 -16,0") }
    val Send: ImageVector by lazy { mono("Send", "M10.03 15.76a3 3 0 0 0-1.8-1.8l-5.71-2.08a1 1 0 0 1 .1-1.8l17-7a1 1 0 0 1 1.3 1.3l-7 17a1 1 0 0 1-1.86-.04z", "M20.7 3.3 9.34 14.66") }
    val Settings: ImageVector by lazy { mono("Settings", "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915", "M9,12a3,3 0 1,0 6,0a3,3 0 1,0 -6,0") }
    val Share: ImageVector by lazy { mono("Share", "M15,5a3,3 0 1,0 6,0a3,3 0 1,0 -6,0", "M3,12a3,3 0 1,0 6,0a3,3 0 1,0 -6,0", "M15,19a3,3 0 1,0 6,0a3,3 0 1,0 -6,0", "M8.59,13.51 L15.42,17.49", "M15.41,6.51 L8.59,10.49") }
    val SkipNext: ImageVector by lazy { mono("SkipNext", "M21 4v16", "M6.029 4.285A2 2 0 0 0 3 6v12a2 2 0 0 0 3.029 1.715l9.997-5.998a2 2 0 0 0 .003-3.432z") }
    val SkipPrevious: ImageVector by lazy { mono("SkipPrevious", "M17.971 4.285A2 2 0 0 1 21 6v12a2 2 0 0 1-3.029 1.715l-9.997-5.998a2 2 0 0 1-.003-3.432z", "M3 20V4") }
    val Sort: ImageVector by lazy { mono("Sort", "m21 16-4 4-4-4", "M17 20V4", "m3 8 4-4 4 4", "M7 4v16") }
    val Speed: ImageVector by lazy { mono("Speed", "m12 14 4-4", "M3.34 19a10 10 0 1 1 17.32 0") }
    val SportsEsports: ImageVector by lazy { mono("SportsEsports", "M17.32 5H6.68a4 4 0 0 0-3.978 3.59l-.017.152C2.604 9.416 2 14.456 2 16a3 3 0 0 0 3 3c1 0 1.5-.5 2-1l1.414-1.414A2 2 0 0 1 9.828 16h4.344a2 2 0 0 1 1.414.586L17 18c.5.5 1 1 2 1a3 3 0 0 0 3-3c0-1.545-.604-6.584-.685-7.258q-.01-.075-.017-.151A4 4 0 0 0 17.32 5", "M6,11 L10,11", "M8,9 L8,13", "M15,12 L15.01,12", "M18,10 L18.01,10") }
    val Stop: ImageVector by lazy { mono("Stop", "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z") }
    val StopCircle: ImageVector by lazy { mono("StopCircle", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0", "M10,9h4a1,1 0 0,1 1,1v4a1,1 0 0,1 -1,1h-4a1,1 0 0,1 -1,-1v-4a1,1 0 0,1 1,-1Z") }
    val Storage: ImageVector by lazy { mono("Storage", "M10 16h.01", "M2.212 11.577a2 2 0 0 0-.212.896V18a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-5.527a2 2 0 0 0-.212-.896L18.55 5.11A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z", "M21.946 12.013H2.054", "M6 16h.01") }
    val SwapVert: ImageVector by lazy { mono("SwapVert", "m21 16-4 4-4-4", "M17 20V4", "m3 8 4-4 4 4", "M7 4v16") }
    val Sync: ImageVector by lazy { mono("Sync", "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8", "M21 3v5h-5", "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16", "M8 16H3v5") }
    val SystemUpdate: ImageVector by lazy { mono("SystemUpdate", "M12 15V3", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "m7 10 5 5 5-5") }
    val TableChart: ImageVector by lazy { mono("TableChart", "M12 3v18", "M3 9h18", "M3 15h18", "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z") }
    val TabletAndroid: ImageVector by lazy { mono("TabletAndroid", "M6,2h12a2,2 0 0,1 2,2v16a2,2 0 0,1 -2,2h-12a2,2 0 0,1 -2,-2v-16a2,2 0 0,1 2,-2Z", "M12,18 L12.01,18") }
    val Tag: ImageVector by lazy { mono("Tag", "M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z", "M7,7.5a0.5,0.5 0 1,0 1,0a0.5,0.5 0 1,0 -1,0") }
    val Terminal: ImageVector by lazy { mono("Terminal", "m7 11 2-2-2-2", "M11 13h4", "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z") }
    val Terrain: ImageVector by lazy { mono("Terrain", "m8 3 4 8 5-5 5 15H2z") }
    val TextFields: ImageVector by lazy { mono("TextFields", "M12 4v16", "M4 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v2", "M9 20h6") }
    val TextSnippet: ImageVector by lazy { mono("TextSnippet", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5", "M10 9H8", "M16 13H8", "M16 17H8") }
    val Timer: ImageVector by lazy { mono("Timer", "M4,14a8,8 0 1,0 16,0a8,8 0 1,0 -16,0", "M10,2 L14,2", "M12,14 L15,11") }
    val TouchApp: ImageVector by lazy { mono("TouchApp", "M22 14a8 8 0 0 1-8 8", "M18 11v-1a2 2 0 0 0-2-2 2 2 0 0 0-2 2", "M14 10V9a2 2 0 0 0-2-2 2 2 0 0 0-2 2v1", "M10 9.5V4a2 2 0 0 0-2-2 2 2 0 0 0-2 2v10", "M18 11a2 2 0 1 1 4 0v3a8 8 0 0 1-8 8h-2c-2.8 0-4.5-.86-5.99-2.34l-3.6-3.6a2 2 0 0 1 2.83-2.82L7 15") }
    val Translate: ImageVector by lazy { mono("Translate", "m5 8 6 6", "m4 14 6-6 2-3", "M2 5h12", "M7 2h1", "m22 22-5-10-5 10", "M14 18h6") }
    val Troubleshoot: ImageVector by lazy { mono("Troubleshoot", "M11 2v2", "M5 2v2", "M5 3H4a2 2 0 0 0-2 2v4a6 6 0 0 0 12 0V5a2 2 0 0 0-2-2h-1", "M8 15a6 6 0 0 0 12 0v-3", "M18,10a2,2 0 1,0 4,0a2,2 0 1,0 -4,0") }
    val Tune: ImageVector by lazy { mono("Tune", "M10 5H3", "M12 19H3", "M14 3v4", "M16 17v4", "M21 12h-9", "M21 19h-5", "M21 5h-7", "M8 10v4", "M8 12H3") }
    val Undo: ImageVector by lazy { mono("Undo", "M9 14 4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5 5.5 5.5 0 0 1-5.5 5.5H11") }
    val UnfoldLess: ImageVector by lazy { mono("UnfoldLess", "m7 20 5-5 5 5", "m7 4 5 5 5-5") }
    val UnfoldMore: ImageVector by lazy { mono("UnfoldMore", "m7 15 5 5 5-5", "m7 9 5-5 5 5") }
    val VerticalAlignBottom: ImageVector by lazy { mono("VerticalAlignBottom", "M22 22V2", "M4,4h12a2,2 0 0,1 2,2v2a2,2 0 0,1 -2,2h-12a2,2 0 0,1 -2,-2v-2a2,2 0 0,1 2,-2Z", "M11,14h5a2,2 0 0,1 2,2v2a2,2 0 0,1 -2,2h-5a2,2 0 0,1 -2,-2v-2a2,2 0 0,1 2,-2Z") }
    val VerticalAlignTop: ImageVector by lazy { mono("VerticalAlignTop", "M2 2v20", "M8,14h5a2,2 0 0,1 2,2v2a2,2 0 0,1 -2,2h-5a2,2 0 0,1 -2,-2v-2a2,2 0 0,1 2,-2Z", "M8,4h12a2,2 0 0,1 2,2v2a2,2 0 0,1 -2,2h-12a2,2 0 0,1 -2,-2v-2a2,2 0 0,1 2,-2Z") }
    val Videocam: ImageVector by lazy { mono("Videocam", "m16 13 5.223 3.482a.5.5 0 0 0 .777-.416V7.87a.5.5 0 0 0-.752-.432L16 10.5", "M4,6h10a2,2 0 0,1 2,2v8a2,2 0 0,1 -2,2h-10a2,2 0 0,1 -2,-2v-8a2,2 0 0,1 2,-2Z") }
    val VideoFile: ImageVector by lazy { mono("VideoFile", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5", "M15.033 13.44a.647.647 0 0 1 0 1.12l-4.065 2.352a.645.645 0 0 1-.968-.56v-4.704a.645.645 0 0 1 .967-.56z") }
    val VideoLibrary: ImageVector by lazy { mono("VideoLibrary", "M7 3v18", "M3 7.5h4", "M3 12h18", "M3 16.5h4", "M17 3v18", "M17 7.5h4", "M17 16.5h4", "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z") }
    val Visibility: ImageVector by lazy { mono("Visibility", "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0", "M9,12a3,3 0 1,0 6,0a3,3 0 1,0 -6,0") }
    val VisibilityOff: ImageVector by lazy { mono("VisibilityOff", "M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.8 10.8 0 0 1-1.444 2.49", "M14.084 14.158a3 3 0 0 1-4.242-4.242", "M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143", "m2 2 20 20") }
    val VolumeDown: ImageVector by lazy { mono("VolumeDown", "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z", "M16 9a5 5 0 0 1 0 6") }
    val VolumeMute: ImageVector by lazy { mono("VolumeMute", "M11 4.702a.7.7 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.7.7 0 0 0 11 19.298z", "m16.5 14.5 5-5", "m16.5 9.5 5 5") }
    val VolumeOff: ImageVector by lazy { mono("VolumeOff", "M11 4.702a.7.7 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.7.7 0 0 0 11 19.298z", "m16.5 14.5 5-5", "m16.5 9.5 5 5") }
    val VolumeUp: ImageVector by lazy { mono("VolumeUp", "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z", "M16 9a5 5 0 0 1 0 6", "M19.364 18.364a9 9 0 0 0 0-12.728") }
    val Warning: ImageVector by lazy { mono("Warning", "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3", "M12 9v4", "M12 17h.01") }
    val WarningAmber: ImageVector by lazy { mono("WarningAmber", "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3", "M12 9v4", "M12 17h.01") }
    val Web: ImageVector by lazy { mono("Web", "M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20", "M2 12h20", "M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0") }
    val Wifi: ImageVector by lazy { mono("Wifi", "M12 20h.01", "M2 8.82a15 15 0 0 1 20 0", "M5 12.859a10 10 0 0 1 14 0", "M8.5 16.429a5 5 0 0 1 7 0") }
    // [T-android-back-chevron] A bare chevron, no shaft. Every back affordance
    // in the app reads this one glyph, so redefining it here re-styles all 34
    // call sites at once (the old lucide arrow-left drew a 14dp horizontal bar
    // beside the head; the reference is the angle alone).
    //
    // The angle is a full 90 degrees (8 across, 8 down) rather than lucide's
    // shallow "m15 18-6-6 6-6", which reads thin and wide beside this app's
    // other 1.75-stroke glyphs. Spans x 7..15, y 4..20 — optically centred in
    // the 24dp box, 1dp narrower than the bar it replaced so a 24dp IconButton
    // keeps the same visual weight.
    val ArrowLeft: ImageVector by lazy { mono("ArrowLeft", "m15 20-8-8 8-8") }
    val LogIn: ImageVector by lazy { mono("LogIn", "m10 17 5-5-5-5", "M15 12H3", "M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4") }
    val Fingerprint: ImageVector by lazy { mono("Fingerprint", "M12 10a2 2 0 0 0-2 2c0 1.02-.1 2.51-.26 4", "M14 13.12c0 2.38 0 6.38-1 8.88", "M17.29 21.02c.12-.6.43-2.3.5-3.02", "M2 12a10 10 0 0 1 18-6", "M2 16h.01", "M21.8 16c.2-2 .131-5.354 0-6", "M5 19.5C5.5 18 6 15 6 12a6 6 0 0 1 .34-2", "M8.65 22c.21-.66.45-1.32.57-2", "M9 6.8a6 6 0 0 1 9 5.2v2") }

    // ---- 服务商官方标志：填充型、带品牌色、按 24 网格居中缩放；调用方必须 tint = Color.Unspecified ----
    private fun brand(
        name: String,
        scale: Float,
        tx: Float,
        ty: Float,
        fill: ComposeBrush,
        vararg pathData: String,
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        builder.addGroup(translationX = tx, translationY = ty, scaleX = scale, scaleY = scale)
        pathData.forEach { d -> builder.addPath(pathData = addPathNodes(d), fill = fill) }
        return builder.build()
    }

    val BrandOpenAI: ImageVector by lazy {
        brand("BrandOpenAI", 1.4414f, -2.4216f, -2.4144f, SolidColor(Color(0xFF0D0D0D)),
            "M11.248 18.25q-.825 0-1.568-.314a 4.3 4.3 0 0 1 -1.32 -.874 a 4 4 0 0 1 -1.304 .214 a 4 4 0 0 1 -2.046 -.544 a 4.27 4.27 0 0 1 -1.518 -1.485 a 4 4 0 0 1 -.56 -2.095 q0-.48.131-1.04A 4.4 4.4 0 0 1 2.04 10.71 a 4.07 4.07 0 0 1 .017 -3.4 a 4.2 4.2 0 0 1 1.056 -1.418 a 3.8 3.8 0 0 1 1.6 -.842 a 3.9 3.9 0 0 1 .76 -1.683 q.593-.759 1.451-1.188a 4.04 4.04 0 0 1 1.832 -.429 q.825 0 1.567.313.742.314 1.32.875a 4 4 0 0 1 1.304 -.215 q1.106 0 2.046.545a 4.14 4.14 0 0 1 1.501 1.485 q.578.941.578 2.095 0 .48-.132 1.04.66.61 1.023 1.419.363.792.363 1.666 0 .892-.38 1.717a 4.3 4.3 0 0 1 -1.072 1.435 a 3.8 3.8 0 0 1 -1.584 .825 a 3.8 3.8 0 0 1 -.775 1.683 a 4.06 4.06 0 0 1 -1.436 1.188 a 4.04 4.04 0 0 1 -1.832 .429 m-4.076-2.062q.825 0 1.435-.347l3.103-1.782a .36 .36 0 0 0 .164 -.313 v-1.42L7.881 14.62a .67 .67 0 0 1 -.726 0 l-3.118-1.798a .5 .5 0 0 1 -.017 .115 v.198q0 .841.396 1.551.413.693 1.139 1.089a 3.2 3.2 0 0 0 1.617 .412 m.165-2.69a .4 .4 0 0 0 .181 .05 q.083 0 .165-.05l1.238-.71-3.977-2.31a .7 .7 0 0 1 -.363 -.643 v-3.58q-.825.362-1.32 1.122a 2.9 2.9 0 0 0 -.495 1.65 q0 .809.413 1.55.412.743 1.072 1.123zm3.91 3.663q.875 0 1.585-.396a 2.96 2.96 0 0 0 1.534 -2.64 v-3.564a .32 .32 0 0 0 -.165 -.297 l-1.254-.726v4.604a .7 .7 0 0 1 -.363 .643 l-3.119 1.799a 3 3 0 0 0 1.783 .577 m.627-6.039V8.878L10.01 7.822 8.129 8.878v2.244l1.881 1.056zM7.057 5.859a .7 .7 0 0 1 .363 -.644 l3.119-1.798a 3 3 0 0 0 -1.782 -.578 q-.874 0-1.584.396A 2.96 2.96 0 0 0 6.05 4.324 a 3.07 3.07 0 0 0 -.396 1.551 v3.547q0 .199.165.314l1.237.726zm8.383 7.887q.825-.364 1.303-1.123.495-.758.495-1.65a 3.15 3.15 0 0 0 -.412 -1.55 q-.413-.743-1.073-1.123l-3.086-1.782q-.099-.065-.181-.049a .3 .3 0 0 0 -.165 .05 l-1.238.692 3.993 2.327a .6 .6 0 0 1 .264 .264 a .64 .64 0 0 1 .1 .363 zm-3.317-8.382a .63 .63 0 0 1 .726 0 l3.135 1.831v-.297q0-.792-.396-1.501a 2.86 2.86 0 0 0 -1.105 -1.155 q-.71-.43-1.65-.43-.825 0-1.436.347L8.294 5.941a .36 .36 0 0 0 -.165 .314 v1.418z",
        )
    }

    val BrandAnthropic: ImageVector by lazy {
        brand("BrandAnthropic", 1f, 0f, 0f, SolidColor(Color(0xFFD97757)),
            "M17.3041 3.541h-3.6718l6.696 16.918H24Zm-10.6082 0L0 20.459h3.7442l1.3693-3.5527h7.0052l1.3693 3.5528h3.7442L10.5363 3.5409Zm-.3712 10.2232 2.2914-5.9456 2.2914 5.9456Z",
        )
    }

    val BrandClaude: ImageVector by lazy {
        brand("BrandClaude", 1f, 0f, 0f, SolidColor(Color(0xFFD97757)),
            "M4.709 15.955l4.72-2.647.08-.23-.08-.128H9.2l-.79-.048-2.698-.073-2.339-.097-2.266-.122-.571-.121L0 11.784l.055-.352.48-.321.686.06 1.52.103 2.278.158 1.652.097 2.449.255h.389l.055-.157-.134-.098-.103-.097-2.358-1.596-2.552-1.688-1.336-.972-.724-.491-.364-.462-.158-1.008.656-.722.881.06.225.061.893.686 1.908 1.476 2.491 1.833.365.304.145-.103.019-.073-.164-.274-1.355-2.446-1.446-2.49-.644-1.032-.17-.619a2.97 2.97 0 01-.104-.729L6.283.134 6.696 0l.996.134.42.364.62 1.414 1.002 2.229 1.555 3.03.456.898.243.832.091.255h.158V9.01l.128-1.706.237-2.095.23-2.695.08-.76.376-.91.747-.492.584.28.48.685-.067.444-.286 1.851-.559 2.903-.364 1.942h.212l.243-.242.985-1.306 1.652-2.064.73-.82.85-.904.547-.431h1.033l.76 1.129-.34 1.166-1.064 1.347-.881 1.142-1.264 1.7-.79 1.36.073.11.188-.02 2.856-.606 1.543-.28 1.841-.315.833.388.091.395-.328.807-1.969.486-2.309.462-3.439.813-.042.03.049.061 1.549.146.662.036h1.622l3.02.225.79.522.474.638-.079.485-1.215.62-1.64-.389-3.829-.91-1.312-.329h-.182v.11l1.093 1.068 2.006 1.81 2.509 2.33.127.578-.322.455-.34-.049-2.205-1.657-.851-.747-1.926-1.62h-.128v.17l.444.649 2.345 3.521.122 1.08-.17.353-.608.213-.668-.122-1.374-1.925-1.415-2.167-1.143-1.943-.14.08-.674 7.254-.316.37-.729.28-.607-.461-.322-.747.322-1.476.389-1.924.315-1.53.286-1.9.17-.632-.012-.042-.14.018-1.434 1.967-2.18 2.945-1.726 1.845-.414.164-.717-.37.067-.662.401-.589 2.388-3.036 1.44-1.882.93-1.086-.006-.158h-.055L4.132 18.56l-1.13.146-.487-.456.061-.746.231-.243 1.908-1.312-.006.006z",
        )
    }

    val BrandGemini: ImageVector by lazy {
        val geminiNodes = addPathNodes(
            "M20.616 10.835a 14.147 14.147 0 0 1 -4.45 -3.001 a 14.111 14.111 0 0 1 -3.678 -6.452 a .503 .503 0 0 0 -.975 0 a 14.134 14.134 0 0 1 -3.679 6.452 a 14.155 14.155 0 0 1 -4.45 3.001 c-.65.28-1.318.505-2.002.678a .502 .502 0 0 0 0 .975 c.684.172 1.35.397 2.002.677a 14.147 14.147 0 0 1 4.45 3.001 a 14.112 14.112 0 0 1 3.679 6.453 a .502 .502 0 0 0 .975 0 c.172-.685.397-1.351.677-2.003a 14.145 14.145 0 0 1 3.001 -4.45 a 14.113 14.113 0 0 1 6.453 -3.678 a .503 .503 0 0 0 0 -.975 a 13.245 13.245 0 0 1 -2.003 -.678 z",
        )
        ImageVector.Builder(
            name = "BrandGemini",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(pathData = geminiNodes, fill = SolidColor(Color(0xFF3186FF)))
            addPath(
                pathData = geminiNodes,
                fill = ComposeBrush.linearGradient(
                    colors = listOf(Color(0xFF08B962), Color(0x0008B962)),
                    start = Offset(7f, 15.5f),
                    end = Offset(11f, 12f),
                ),
            )
            addPath(
                pathData = geminiNodes,
                fill = ComposeBrush.linearGradient(
                    colors = listOf(Color(0xFFF94543), Color(0x00F94543)),
                    start = Offset(8f, 5.5f),
                    end = Offset(11.5f, 11f),
                ),
            )
            addPath(
                pathData = geminiNodes,
                fill = ComposeBrush.linearGradient(
                    0.0f to Color(0xFFFABC12),
                    0.46f to Color(0x00FABC12),
                    start = Offset(3.5f, 13.5f),
                    end = Offset(17.5f, 12f),
                ),
            )
        }.build()
    }

    val BrandDeepSeek: ImageVector by lazy {
        brand("BrandDeepSeek", 1f, 0f, 0f, SolidColor(Color(0xFF4D6BFE)),
            "M23.748 4.482c-.254-.124-.364.113-.512.234-.051.039-.094.09-.137.136-.372.397-.806.657-1.373.626-.829-.046-1.537.214-2.163.848-.133-.782-.575-1.248-1.247-1.548-.352-.156-.708-.311-.955-.65-.172-.241-.219-.51-.305-.774-.055-.16-.11-.323-.293-.35-.2-.031-.278.136-.356.276-.313.572-.434 1.202-.422 1.84.027 1.436.633 2.58 1.838 3.393.137.093.172.187.129.323-.082.28-.18.552-.266.833-.055.179-.137.217-.329.14a 5.526 5.526 0 0 1 -1.736 -1.18 c-.857-.828-1.631-1.742-2.597-2.458a 11.365 11.365 0 0 0 -.689 -.471 c-.985-.957.13-1.743.388-1.836.27-.098.093-.432-.779-.428-.872.004-1.67.295-2.687.684a 3.055 3.055 0 0 1 -.465 .137 a 9.597 9.597 0 0 0 -2.883 -.102 c-1.885.21-3.39 1.102-4.497 2.623C.082 8.606-.231 10.684.152 12.85c.403 2.284 1.569 4.175 3.36 5.653 1.858 1.533 3.997 2.284 6.438 2.14 1.482-.085 3.133-.284 4.994-1.86.47.234.962.327 1.78.397.63.059 1.236-.03 1.705-.128.735-.156.684-.837.419-.961-2.155-1.004-1.682-.595-2.113-.926 1.096-1.296 2.746-2.642 3.392-7.003.05-.347.007-.565 0-.845-.004-.17.035-.237.23-.256a 4.173 4.173 0 0 0 1.545 -.475 c1.396-.763 1.96-2.015 2.093-3.517.02-.23-.004-.467-.247-.588zM11.581 18c-2.089-1.642-3.102-2.183-3.52-2.16-.392.024-.321.471-.235.763.09.288.207.486.371.739.114.167.192.416-.113.603-.673.416-1.842-.14-1.897-.167-1.361-.802-2.5-1.86-3.301-3.307-.774-1.393-1.224-2.887-1.298-4.482-.02-.386.093-.522.477-.592a 4.696 4.696 0 0 1 1.529 -.039 c2.132.312 3.946 1.265 5.468 2.774.868.86 1.525 1.887 2.202 2.891.72 1.066 1.494 2.082 2.48 2.914.348.292.625.514.891.677-.802.09-2.14.11-3.054-.614zm1-6.44a .306 .306 0 0 1 .415 -.287 a .302 .302 0 0 1 .2 .288 a .306 .306 0 0 1 -.31 .307 a .303 .303 0 0 1 -.304 -.308 zm3.11 1.596c-.2.081-.399.151-.59.16a 1.245 1.245 0 0 1 -.798 -.254 c-.274-.23-.47-.358-.552-.758a 1.73 1.73 0 0 1 .016 -.588 c.07-.327-.008-.537-.239-.727-.187-.156-.426-.199-.688-.199a .559 .559 0 0 1 -.254 -.078 c-.11-.054-.2-.19-.114-.358.028-.054.16-.186.192-.21.356-.202.767-.136 1.146.016.352.144.618.408 1.001.782.391.451.462.576.685.914.176.265.336.537.445.848.067.195-.019.354-.25.452z",
        )
    }

    val BrandQwen: ImageVector by lazy {
        brand("BrandQwen", 1f, 0f, 0f, SolidColor(Color(0xFF082DFF)),
            "M19.713 2.825h-5.907c0-.251-.066-.503-.196-.728L12.819.728A1.46 1.46 0 0 0 11.559 0h-1.58c-.52 0-1 .275-1.26.728l-2.42 4.19a1.45 1.45 0 0 0 0 1.453l.791 1.37c.26.448.74.727 1.26.727h11.36c.52 0 1-.275 1.26-.728l.79-1.37a1.45 1.45 0 0 0 0-1.451l-.79-1.37a1.46 1.46 0 0 0-1.26-.728zM.195 9.905l2.951 5.115a1.46 1.46 0 0 0-.531.531l-.791 1.37a1.45 1.45 0 0 0 0 1.452l.79 1.37c.26.448.74.727 1.26.727h4.84c.52 0 1-.275 1.26-.728l.79-1.37a1.45 1.45 0 0 0 0-1.451L5.086 7.083a1.46 1.46 0 0 0-1.26-.728h-1.58c-.52 0-1 .276-1.26.728l-.79 1.37a1.45 1.45 0 0 0 0 1.452m15.888 13.367 2.951-5.115c.217.125.469.196.728.196h1.582c.52 0 1-.275 1.26-.728l.79-1.37a1.45 1.45 0 0 0 0-1.451l-2.42-4.191a1.46 1.46 0 0 0-1.259-.728h-1.582c-.52 0-1 .276-1.259.728l-5.678 9.838a1.45 1.45 0 0 0 0 1.452l.79 1.37c.26.448.74.727 1.26.727h1.582c.52 0 1-.275 1.26-.728z",
        )
    }

    val BrandZhipu: ImageVector by lazy {
        brand("BrandZhipu", 1f, 0f, 0f, SolidColor(Color(0xFF3859FF)),
            "M11.991 23.503a .24 .24 0 0 0 -.244 .248 a .24 .24 0 0 0 .244 .249 a .24 .24 0 0 0 .245 -.249 a .24 .24 0 0 0 -.22 -.247 l-.025-.001zM9.671 5.365a 1.697 1.697 0 0 1 1.099 2.132 l-.071.172-.016.04-.018.054c-.07.16-.104.32-.104.498-.035.71.47 1.279 1.186 1.314h.366c1.309.053 2.338 1.173 2.286 2.523-.052 1.332-1.152 2.38-2.478 2.327h-.174c-.715.018-1.274.64-1.239 1.368 0 .124.018.23.053.337.209.373.54.658.96.8.75.23 1.517-.125 1.9-.782l.018-.035c.402-.64 1.17-.96 1.92-.711.854.284 1.378 1.226 1.099 2.167a 1.661 1.661 0 0 1 -2.077 1.102 a 1.711 1.711 0 0 1 -.907 -.711 l-.017-.035c-.2-.323-.463-.58-.851-.711l-.056-.018a 1.646 1.646 0 0 0 -1.954 .746 a 1.66 1.66 0 0 1 -1.065 .764 a 1.677 1.677 0 0 1 -1.989 -1.279 c-.209-.906.332-1.83 1.257-2.043a 1.51 1.51 0 0 1 .296 -.035 h.018c.68-.071 1.151-.622 1.116-1.333a 1.307 1.307 0 0 0 -.227 -.693 a 2.515 2.515 0 0 1 -.366 -1.403 a 2.39 2.39 0 0 1 .366 -1.208 c.14-.195.21-.444.227-.693.018-.71-.506-1.261-1.186-1.332l-.07-.018a 1.43 1.43 0 0 1 -.299 -.07 l-.05-.019a 1.7 1.7 0 0 1 -1.047 -2.114 a 1.68 1.68 0 0 1 2.094 -1.101 zm-5.575 10.11c.26-.264.639-.367.994-.27.355.096.633.379.728.74.095.362-.007.748-.267 1.013-.402.41-1.053.41-1.455 0a 1.062 1.062 0 0 1 0 -1.482 zm14.845-.294c.359-.09.738.024.992.297.254.274.344.665.237 1.025-.107.36-.396.634-.756.718-.551.128-1.1-.22-1.23-.781a 1.05 1.05 0 0 1 .757 -1.26 zm-.064-4.39c.314.32.49.753.49 1.206 0 .452-.176.886-.49 1.206-.315.32-.74.5-1.185.5-.444 0-.87-.18-1.184-.5a 1.727 1.727 0 0 1 0 -2.412 a 1.654 1.654 0 0 1 2.369 0 zm-11.243.163c.364.484.447 1.128.218 1.691a 1.665 1.665 0 0 1 -2.188 .923 c-.855-.36-1.26-1.358-.907-2.228a 1.68 1.68 0 0 1 1.33 -1.038 c.593-.08 1.183.169 1.547.652zm11.545-4.221c.368 0 .708.2.892.524.184.324.184.724 0 1.048a 1.026 1.026 0 0 1 -.892 .524 c-.568 0-1.03-.47-1.03-1.048 0-.579.462-1.048 1.03-1.048zm-14.358 0c.368 0 .707.2.891.524.184.324.184.724 0 1.048a 1.026 1.026 0 0 1 -.891 .524 c-.569 0-1.03-.47-1.03-1.048 0-.579.461-1.048 1.03-1.048zm10.031-1.475c.925 0 1.675.764 1.675 1.706s-.75 1.705-1.675 1.705-1.674-.763-1.674-1.705c0-.942.75-1.706 1.674-1.706zm-2.626-.684c.362-.082.653-.356.761-.718a 1.062 1.062 0 0 0 -.238 -1.028 a 1.017 1.017 0 0 0 -.996 -.294 c-.547.14-.881.7-.752 1.257.13.558.675.907 1.225.783zm0 16.876c.359-.087.644-.36.75-.72a 1.062 1.062 0 0 0 -.237 -1.019 a 1.018 1.018 0 0 0 -.985 -.301 a 1.037 1.037 0 0 0 -.762 .717 c-.108.361-.017.754.239 1.028.245.263.606.377.953.305l.043-.01zM17.19 3.5a .631 .631 0 0 0 .628 -.64 c0-.355-.279-.64-.628-.64a .631 .631 0 0 0 -.628 .64 c0 .355.28.64.628.64zm-10.38 0a .631 .631 0 0 0 .628 -.64 c0-.355-.28-.64-.628-.64a .631 .631 0 0 0 -.628 .64 c0 .355.279.64.628.64zm-5.182 7.852a .631 .631 0 0 0 -.628 .64 c0 .354.28.639.628.639a .63 .63 0 0 0 .627 -.606 l.001-.034a .62 .62 0 0 0 -.628 -.64 zm5.182 9.13a .631 .631 0 0 0 -.628 .64 c0 .355.279.64.628.64a .631 .631 0 0 0 .628 -.64 c0-.355-.28-.64-.628-.64zm10.38.018a .631 .631 0 0 0 -.628 .64 c0 .355.28.64.628.64a .631 .631 0 0 0 .628 -.64 c0-.355-.279-.64-.628-.64zm5.182-9.148a .631 .631 0 0 0 -.628 .64 c0 .354.279.639.628.639a .631 .631 0 0 0 .628 -.64 c0-.355-.28-.64-.628-.64zm-.384-4.992a .24 .24 0 0 0 .244 -.249 a .24 .24 0 0 0 -.244 -.249 a .24 .24 0 0 0 -.244 .249 c0 .142.122.249.244.249zM11.991.497a .24 .24 0 0 0 .245 -.248 A .24 .24 0 0 0 11.99 0 a .24 .24 0 0 0 -.244 .249 c0 .133.108.236.223.247l.021.001zM2.011 6.36a .24 .24 0 0 0 .245 -.249 a .24 .24 0 0 0 -.244 -.249 a .24 .24 0 0 0 -.244 .249 a .24 .24 0 0 0 .244 .249 zm0 11.263a .24 .24 0 0 0 -.243 .248 a .24 .24 0 0 0 .244 .249 a .24 .24 0 0 0 .244 -.249 a .252 .252 0 0 0 -.244 -.248 zm19.995-.018a .24 .24 0 0 0 -.245 .248 a .24 .24 0 0 0 .245 .25 a .24 .24 0 0 0 .244 -.25 a .252 .252 0 0 0 -.244 -.248 z",
        )
    }

    val BrandMiniMax: ImageVector by lazy {
        brand(
            "BrandMiniMax",
            1f,
            0f,
            0f,
            ComposeBrush.linearGradient(
                colors = listOf(Color(0xFFE2167E), Color(0xFFFE603C)),
                start = Offset(0f, 12f),
                end = Offset(24f, 12f),
            ),
            "M16.278 2c1.156 0 2.093.927 2.093 2.07v12.501a .74 .74 0 0 0 .744 .709 a .74 .74 0 0 0 .743 -.709 V9.099a 2.06 2.06 0 0 1 2.071 -2.049 A 2.06 2.06 0 0 1 24 9.1 v6.561a .649 .649 0 0 1 -.652 .645 a .649 .649 0 0 1 -.653 -.645 V9.1a .762 .762 0 0 0 -.766 -.758 a .762 .762 0 0 0 -.766 .758 v7.472a 2.037 2.037 0 0 1 -2.048 2.026 a 2.037 2.037 0 0 1 -2.048 -2.026 v-12.5a .785 .785 0 0 0 -.788 -.753 a .785 .785 0 0 0 -.789 .752 l-.001 15.904A 2.037 2.037 0 0 1 13.441 22 a 2.037 2.037 0 0 1 -2.048 -2.026 V18.04c0-.356.292-.645.652-.645.36 0 .652.289.652.645v1.934c0 .263.142.506.372.638.23.131.514.131.744 0a .734 .734 0 0 0 .372 -.638 V4.07c0-1.143.937-2.07 2.093-2.07zm-5.674 0c1.156 0 2.093.927 2.093 2.07v11.523a .648 .648 0 0 1 -.652 .645 a .648 .648 0 0 1 -.652 -.645 V4.07a .785 .785 0 0 0 -.789 -.78 a .785 .785 0 0 0 -.789 .78 v14.013a 2.06 2.06 0 0 1 -2.07 2.048 a 2.06 2.06 0 0 1 -2.071 -2.048 V9.1a .762 .762 0 0 0 -.766 -.758 a .762 .762 0 0 0 -.766 .758 v3.8a 2.06 2.06 0 0 1 -2.071 2.049 A 2.06 2.06 0 0 1 0 12.9 v-1.378c0-.357.292-.646.652-.646.36 0 .653.29.653.646V12.9c0 .418.343.757.766.757s.766-.339.766-.757V9.099a 2.06 2.06 0 0 1 2.07 -2.048 a 2.06 2.06 0 0 1 2.071 2.048 v8.984c0 .419.343.758.767.758.423 0 .766-.339.766-.758V4.07c0-1.143.937-2.07 2.093-2.07z",
        )
    }

    val BrandGrok: ImageVector by lazy {
        brand("BrandGrok", 1f, 0f, 0f, SolidColor(Color(0xFF0D0D0D)),
            "M9.27 15.29l7.978-5.897c.391-.29.95-.177 1.137.272.98 2.369.542 5.215-1.41 7.169-1.951 1.954-4.667 2.382-7.149 1.406l-2.711 1.257c3.889 2.661 8.611 2.003 11.562-.953 2.341-2.344 3.066-5.539 2.388-8.42l.006.007c-.983-4.232.242-5.924 2.75-9.383.06-.082.12-.164.179-.248l-3.301 3.305v-.01L9.267 15.292M7.623 16.723c-2.792-2.67-2.31-6.801.071-9.184 1.761-1.763 4.647-2.483 7.166-1.425l2.705-1.25a7.808 7.808 0 00-1.829-1A8.975 8.975 0 005.984 5.83c-2.533 2.536-3.33 6.436-1.962 9.764 1.022 2.487-.653 4.246-2.34 6.022-.599.63-1.199 1.259-1.682 1.925l7.62-6.815",
        )
    }

    val BrandXAI: ImageVector by lazy {
        brand("BrandXAI", 0.0464f, 1.1814f, 0f, SolidColor(Color(0xFF0D0D0D)),
            "M0.12 182.71L234.14 516.92L338.15 516.92L104.13 182.71Z",
            "M0 516.92L104.08 516.92L156.08 442.67L104.04 368.34Z",
            "M466.04 0L361.96 0L182.1 256.86L234.15 331.18Z",
            "M380.78 516.92L466.04 516.92L466.04 37.16L380.78 158.92Z",
        )
    }

    val BrandKimi: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandKimi",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = addPathNodes("M21.846 0a1.923 1.923 0 110 3.846H20.15a.226.226 0 01-.227-.226V1.923C19.923.861 20.784 0 21.846 0z"),
                fill = SolidColor(Color(0xFF1783FF)),
            )
            addPath(
                pathData = addPathNodes("M11.065 11.199l7.257-7.2c.137-.136.06-.41-.116-.41H14.3a.164.164 0 00-.117.051l-7.82 7.756c-.122.12-.302.013-.302-.179V3.82c0-.127-.083-.23-.185-.23H3.186c-.103 0-.186.103-.186.23V19.77c0 .128.083.23.186.23h2.69c.103 0 .186-.102.186-.23v-3.25c0-.069.025-.135.069-.178l2.424-2.406a.158.158 0 01.205-.023l6.484 4.772a7.677 7.677 0 003.453 1.283c.108.012.2-.095.2-.23v-3.06c0-.117-.07-.212-.164-.227a5.028 5.028 0 01-2.027-.807l-5.613-4.064c-.117-.078-.132-.279-.028-.381z"),
                fill = SolidColor(Color(0xFF0D0D0D)),
            )
        }.build()
    }

    val BrandOpenRouter: ImageVector by lazy {
        brand("BrandOpenRouter", 1f, 0f, 0f, SolidColor(Color(0xFF6467F2)),
            "M18.654 3.87a 5.087 5.087 0 1 1 0 10.174 L23.7 19.09c.64.641.187 1.737-.72 1.737H8.48a 8.479 8.479 0 0 1 0 -16.958 h10.175zM8.479 7.26a 5.087 5.087 0 1 0 0 10.176 a 5.087 5.087 0 0 0 0 -10.175 z",
        )
    }

    val BrandCopilot: ImageVector by lazy {
        brand("BrandCopilot", 1f, 0f, 0f, SolidColor(Color(0xFF6E5494)),
            "M19.245 5.364c1.322 1.36 1.877 3.216 2.11 5.817.622 0 1.2.135 1.592.654l.73.964c.21.278.323.61.323.955v2.62c0 .339-.173.669-.453.868C20.239 19.602 16.157 21.5 12 21.5c-4.6 0-9.205-2.583-11.547-4.258-.28-.2-.452-.53-.453-.868v-2.62c0-.345.113-.679.321-.956l.73-.963c.392-.517.974-.654 1.593-.654l.029-.297c.25-2.446.81-4.213 2.082-5.52 2.461-2.54 5.71-2.851 7.146-2.864h.198c1.436.013 4.685.323 7.146 2.864zm-7.244 4.328c-.284 0-.613.016-.962.05-.123.447-.305.85-.57 1.108-1.05 1.023-2.316 1.18-2.994 1.18-.638 0-1.306-.13-1.851-.464-.516.165-1.012.403-1.044.996a65.882 65.882 0 00-.063 2.884l-.002.48c-.002.563-.005 1.126-.013 1.69.002.326.204.63.51.765 2.482 1.102 4.83 1.657 6.99 1.657 2.156 0 4.504-.555 6.985-1.657a.854.854 0 00.51-.766c.03-1.682.006-3.372-.076-5.053-.031-.596-.528-.83-1.046-.996-.546.333-1.212.464-1.85.464-.677 0-1.942-.157-2.993-1.18-.266-.258-.447-.661-.57-1.108-.32-.032-.64-.049-.96-.05zm-2.525 4.013c.539 0 .976.426.976.95v1.753c0 .525-.437.95-.976.95a.964.964 0 01-.976-.95v-1.752c0-.525.437-.951.976-.951zm5 0c.539 0 .976.426.976.95v1.753c0 .525-.437.95-.976.95a.964.964 0 01-.976-.95v-1.752c0-.525.437-.951.976-.951zM7.635 5.087c-1.05.102-1.935.438-2.385.906-.975 1.037-.765 3.668-.21 4.224.405.394 1.17.657 1.995.657h.09c.649-.013 1.785-.176 2.73-1.11.435-.41.705-1.433.675-2.47-.03-.834-.27-1.52-.63-1.813-.39-.336-1.275-.482-2.265-.394zm6.465.394c-.36.292-.6.98-.63 1.813-.03 1.037.24 2.06.675 2.47.968.957 2.136 1.104 2.776 1.11h.044c.825 0 1.59-.263 1.995-.657.555-.556.765-3.187-.21-4.224-.45-.468-1.335-.804-2.385-.906-.99-.088-1.875.058-2.265.394zM12 7.615c-.24 0-.525.015-.84.044.03.16.045.336.06.526l-.001.159a2.94 2.94 0 01-.014.25c.225-.022.425-.027.612-.028h.366c.187 0 .387.006.612.028-.015-.146-.015-.277-.015-.409.015-.19.03-.365.06-.526a9.29 9.29 0 00-.84-.044z",
        )
    }

    val BrandOllama: ImageVector by lazy {
        brand("BrandOllama", 1f, 0f, 0f, SolidColor(Color(0xFF0D0D0D)),
            "M7.905 1.09c.216.085.411.225.588.41.295.306.544.744.734 1.263.191.522.315 1.1.362 1.68a 5.054 5.054 0 0 1 2.049 -.636 l.051-.004c.87-.07 1.73.087 2.48.474.101.053.2.11.297.17.05-.569.172-1.134.36-1.644.19-.52.439-.957.733-1.264a 1.67 1.67 0 0 1 .589 -.41 c.257-.1.53-.118.796-.042.401.114.745.368 1.016.737.248.337.434.769.561 1.287.23.934.27 2.163.115 3.645l.053.04.026.019c.757.576 1.284 1.397 1.563 2.35.435 1.487.216 3.155-.534 4.088l-.018.021.002.003c.417.762.67 1.567.724 2.4l.002.03c.064 1.065-.2 2.137-.814 3.19l-.007.01.01.024c.472 1.157.62 2.322.438 3.486l-.006.039a .651 .651 0 0 1 -.747 .536 a .648 .648 0 0 1 -.54 -.742 c.167-1.033.01-2.069-.48-3.123a .643 .643 0 0 1 .04 -.617 l.004-.006c.604-.924.854-1.83.8-2.72-.046-.779-.325-1.544-.8-2.273a .644 .644 0 0 1 .18 -.886 l.009-.006c.243-.159.467-.565.58-1.12a 4.229 4.229 0 0 0 -.095 -1.974 c-.205-.7-.58-1.284-1.105-1.683-.595-.454-1.383-.673-2.38-.61a .653 .653 0 0 1 -.632 -.371 c-.314-.665-.772-1.141-1.343-1.436a 3.288 3.288 0 0 0 -1.772 -.332 c-1.245.099-2.343.801-2.67 1.686a .652 .652 0 0 1 -.61 .425 c-1.067.002-1.893.252-2.497.703-.522.39-.878.935-1.066 1.588a 4.07 4.07 0 0 0 -.068 1.886 c.112.558.331 1.02.582 1.269l.008.007c.212.207.257.53.109.785-.36.622-.629 1.549-.673 2.44-.05 1.018.186 1.902.719 2.536l.016.019a .643 .643 0 0 1 .095 .69 c-.576 1.236-.753 2.252-.562 3.052a .652 .652 0 0 1 -1.269 .298 c-.243-1.018-.078-2.184.473-3.498l.014-.035-.008-.012a 4.339 4.339 0 0 1 -.598 -1.309 l-.005-.019a 5.764 5.764 0 0 1 -.177 -1.785 c.044-.91.278-1.842.622-2.59l.012-.026-.002-.002c-.293-.418-.51-.953-.63-1.545l-.005-.024a 5.352 5.352 0 0 1 .093 -2.49 c.262-.915.777-1.701 1.536-2.269.06-.045.123-.09.186-.132-.159-1.493-.119-2.73.112-3.67.127-.518.314-.95.562-1.287.27-.368.614-.622 1.015-.737.266-.076.54-.059.797.042zm4.116 9.09c.936 0 1.8.313 2.446.855.63.527 1.005 1.235 1.005 1.94 0 .888-.406 1.58-1.133 2.022-.62.375-1.451.557-2.403.557-1.009 0-1.871-.259-2.493-.734-.617-.47-.963-1.13-.963-1.845 0-.707.398-1.417 1.056-1.946.668-.537 1.55-.849 2.485-.849zm0 .896a 3.07 3.07 0 0 0 -1.916 .65 c-.461.37-.722.835-.722 1.25 0 .428.21.829.61 1.134.455.347 1.124.548 1.943.548.799 0 1.473-.147 1.932-.426.463-.28.7-.686.7-1.257 0-.423-.246-.89-.683-1.256-.484-.405-1.14-.643-1.864-.643zm.662 1.21l.004.004c.12.151.095.37-.056.49l-.292.23v.446a .375 .375 0 0 1 -.376 .373 a .375 .375 0 0 1 -.376 -.373 v-.46l-.271-.218a .347 .347 0 0 1 -.052 -.49 a .353 .353 0 0 1 .494 -.051 l.215.172.22-.174a .353 .353 0 0 1 .49 .051 zm-5.04-1.919c.478 0 .867.39.867.871a .87 .87 0 0 1 -.868 .871 a .87 .87 0 0 1 -.867 -.87 a .87 .87 0 0 1 .867 -.872 zm8.706 0c.48 0 .868.39.868.871a .87 .87 0 0 1 -.868 .871 a .87 .87 0 0 1 -.867 -.87 a .87 .87 0 0 1 .867 -.872 zM7.44 2.3l-.003.002a .659 .659 0 0 0 -.285 .238 l-.005.006c-.138.189-.258.467-.348.832-.17.692-.216 1.631-.124 2.782.43-.128.899-.208 1.404-.237l.01-.001.019-.034c.046-.082.095-.161.148-.239.123-.771.022-1.692-.253-2.444-.134-.364-.297-.65-.453-.813a .628 .628 0 0 0 -.107 -.09 L7.44 2.3zm9.174.04l-.002.001a .628 .628 0 0 0 -.107 .09 c-.156.163-.32.45-.453.814-.29.794-.387 1.776-.23 2.572l.058.097.008.014h.03a 5.184 5.184 0 0 1 1.466 .212 c.086-1.124.038-2.043-.128-2.722-.09-.365-.21-.643-.349-.832l-.004-.006a .659 .659 0 0 0 -.285 -.239 h-.004z",
        )
    }

    val BrandGemma: ImageVector by lazy {
        brand(
            "BrandGemma",
            1f,
            0f,
            0f,
            ComposeBrush.linearGradient(
                0f to Color(0xFF446EFF),
                0.3666f to Color(0xFF2E96FF),
                0.8322f to Color(0xFFB1C5FF),
                start = Offset(5.86f, 18.14f),
                end = Offset(18.05f, 6.05f),
            ),
            "M12.34 5.953a 8.233 8.233 0 0 1 -.247 -1.125 V3.72a 8.25 8.25 0 0 1 5.562 2.232 H12.34zm-.69 0c.113-.373.199-.755.257-1.145V3.72a 8.25 8.25 0 0 0 -5.562 2.232 h5.304zm-5.433.187h5.373a 7.98 7.98 0 0 1 -.267 .696 a 8.41 8.41 0 0 1 -1.76 2.65 L6.216 6.14zm-.264-.187H2.977v.187h2.915a 8.436 8.436 0 0 0 -2.357 5.767 H0v.186h3.535a 8.436 8.436 0 0 0 2.357 5.767 H2.977v.186h2.976v2.977h.187v-2.915a 8.436 8.436 0 0 0 5.767 2.357 V24h.186v-3.535a 8.436 8.436 0 0 0 5.767 -2.357 v2.915h.186v-2.977h2.977v-.186h-2.915a 8.436 8.436 0 0 0 2.357 -5.767 H24v-.186h-3.535a 8.436 8.436 0 0 0 -2.357 -5.767 h2.915v-.187h-2.977V2.977h-.186v2.915a 8.436 8.436 0 0 0 -5.767 -2.357 V0h-.186v3.535A 8.436 8.436 0 0 0 6.14 5.892 V2.977h-.187v2.976zm6.14 14.326a 8.25 8.25 0 0 0 5.562 -2.233 H12.34c-.108.367-.19.743-.247 1.126v1.107zm-.186-1.087a 8.015 8.015 0 0 0 -.258 -1.146 H6.345a 8.25 8.25 0 0 0 5.562 2.233 v-1.087zm-8.186-7.285h1.107a 8.23 8.23 0 0 0 1.125 -.247 V6.345a 8.25 8.25 0 0 0 -2.232 5.562 zm1.087.186H3.72a 8.25 8.25 0 0 0 2.232 5.562 v-5.304a 8.012 8.012 0 0 0 -1.145 -.258 zm15.47-.186a 8.25 8.25 0 0 0 -2.232 -5.562 v5.315c.367.108.743.19 1.126.247h1.107zm-1.086.186c-.39.058-.772.144-1.146.258v5.304a 8.25 8.25 0 0 0 2.233 -5.562 h-1.087zm-1.332 5.69V12.41a 7.97 7.97 0 0 0 -.696 .267 a 8.409 8.409 0 0 0 -2.65 1.76 l3.346 3.346zm0-6.18v-5.45l-.012-.013h-5.451c.076.235.162.468.26.696a 8.698 8.698 0 0 0 1.819 2.688 a 8.698 8.698 0 0 0 2.688 1.82 c.228.097.46.183.696.259zM6.14 17.848V12.41c.235.078.468.167.696.267a 8.403 8.403 0 0 1 2.688 1.799 a 8.404 8.404 0 0 1 1.799 2.688 c.1.228.19.46.267.696H6.152l-.012-.012zm0-6.245V6.326l3.29 3.29a 8.716 8.716 0 0 1 -2.594 1.728 a 8.14 8.14 0 0 1 -.696 .259 zm6.257 6.257h5.277l-3.29-3.29a 8.716 8.716 0 0 0 -1.728 2.594 a 8.135 8.135 0 0 0 -.259 .696 zm-2.347-7.81a 9.435 9.435 0 0 1 -2.88 1.96 a 9.14 9.14 0 0 1 2.88 1.94 a 9.14 9.14 0 0 1 1.94 2.88 a 9.435 9.435 0 0 1 1.96 -2.88 a 9.14 9.14 0 0 1 2.88 -1.94 a 9.435 9.435 0 0 1 -2.88 -1.96 a 9.434 9.434 0 0 1 -1.96 -2.88 a 9.14 9.14 0 0 1 -1.94 2.88 z",
        )
    }

    val BrandDoubao: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandDoubao",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = addPathNodes("M5.31 15.756c.172-3.75 1.883-5.999 2.549-6.739-3.26 2.058-5.425 5.658-6.358 8.308v1.12C1.501 21.513 4.226 24 7.59 24a6.59 6.59 0 002.2-.375c.353-.12.7-.248 1.039-.378.913-.899 1.65-1.91 2.243-2.992-4.877 2.431-7.974.072-7.763-4.5l.002.001z"),
                fill = SolidColor(Color(0xFF1E37FC)),
            )
            addPath(
                pathData = addPathNodes("M22.57 10.283c-1.212-.901-4.109-2.404-7.397-2.8.295 3.792.093 8.766-2.1 12.773a12.782 12.782 0 01-2.244 2.992c3.764-1.448 6.746-3.457 8.596-5.219 2.82-2.683 3.353-5.178 3.361-6.66a2.737 2.737 0 00-.216-1.084v-.002z"),
                fill = SolidColor(Color(0xFF37E1BE)),
            )
            addPath(
                pathData = addPathNodes("M14.303 1.867C12.955.7 11.248 0 9.39 0 7.532 0 5.883.677 4.545 1.807 2.791 3.29 1.627 5.557 1.5 8.125v9.201c.932-2.65 3.097-6.25 6.357-8.307.5-.318 1.025-.595 1.569-.829 1.883-.801 3.878-.932 5.746-.706-.222-2.83-.718-5.002-.87-5.617h.001z"),
                fill = SolidColor(Color(0xFFA569FF)),
            )
            addPath(
                pathData = addPathNodes("M17.305 4.961a199.47 199.47 0 01-1.08-1.094c-.202-.213-.398-.419-.586-.622l-1.333-1.378c.151.615.648 2.786.869 5.617 3.288.395 6.185 1.898 7.396 2.8-1.306-1.275-3.475-3.487-5.266-5.323z"),
                fill = SolidColor(Color(0xFF1E37FC)),
            )
        }.build()
    }

    val BrandMistral: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandMistral",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(addPathNodes("M3.428 3.4h3.429v3.428H3.428V3.4zm13.714 0h3.43v3.428h-3.43V3.4z"), fill = SolidColor(Color(0xFFFFD700)))
            addPath(addPathNodes("M3.428 6.828h6.857v3.429H3.429V6.828zm10.286 0h6.857v3.429h-6.857V6.828z"), fill = SolidColor(Color(0xFFFFAF00)))
            addPath(addPathNodes("M3.428 10.258h17.144v3.428H3.428v-3.428z"), fill = SolidColor(Color(0xFFFF8205)))
            addPath(addPathNodes("M3.428 13.686h3.429v3.428H3.428v-3.428zm6.858 0h3.429v3.428h-3.429v-3.428zm6.856 0h3.43v3.428h-3.43v-3.428z"), fill = SolidColor(Color(0xFFFA500F)))
            addPath(addPathNodes("M0 17.114h10.286v3.429H0v-3.429zm13.714 0H24v3.429H13.714v-3.429z"), fill = SolidColor(Color(0xFFE10500)))
        }.build()
    }

    val BrandMeta: ImageVector by lazy {
        brand(
            "BrandMeta",
            1f,
            0f,
            0f,
            SolidColor(Color(0xFF0082FB)),
            "M6.915 4.03c-1.968 0-3.683 1.28-4.833 3.321C1.085 9.124 0.5 11.498 0.5 13.76c0 2.752 1.243 4.864 3.49 4.864 1.663 0 3.046-.834 5.05-4.324l1.39-2.46 1.56 2.735c1.737 3.06 2.948 3.99 4.863 3.99 2.313 0 3.647-2.087 3.647-4.883 0-2.297-.617-4.703-1.666-6.494C17.668 5.21 15.96 4.03 14.084 4.03c-1.57 0-2.903.756-4.104 2.133-.35.4-.683.854-1.01 1.353-.34-.51-.69-.976-1.06-1.38C6.75 4.8 5.44 4.03 6.915 4.03zm-.088 2.435c.86 0 1.692.54 2.52 1.567l1.05 1.377-2.364 4.18c-1.464 2.59-2.25 3.164-3.175 3.164-1.045 0-1.63-1.028-1.63-2.993 0-1.74.455-3.663 1.225-5.043.733-1.31 1.533-2.252 2.374-2.252zm7.266 0c.852 0 1.682.976 2.426 2.297.767 1.363 1.213 3.266 1.213 5.004 0 1.98-.593 2.987-1.67 2.987-.972 0-1.697-.613-3.144-3.16l-1.91-3.368 1.07-1.477c.747-.983 1.43-2.283 2.015-2.283z",
        )
    }

    val BrandPerplexity: ImageVector by lazy {
        brand(
            "BrandPerplexity",
            1f,
            0f,
            0f,
            SolidColor(Color(0xFF22B8CD)),
            "M19.785 0v7.272H22.5V17.62h-2.935V24l-7.037-6.194v6.145h-1.091v-6.152L4.392 24v-6.465H1.5V7.188h2.884V0l7.053 6.494V.19h1.09v6.49L19.786 0zm-7.257 9.044v7.319l5.946 5.234V14.44l-5.946-5.397zm-1.099-.08l-5.946 5.398v7.235l5.946-5.234V8.965zm8.136 7.58h1.844V8.349H13.46l6.105 5.54v2.655zm-8.982-8.28H2.59v8.195h1.8v-2.576l6.192-5.62zM5.475 2.476v4.71h5.115l-5.115-4.71zm13.219 0l-5.115 4.71h5.115v-4.71z",
        )
    }

    val BrandCohere: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandCohere",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(addPathNodes("M8.128 14.099c.592 0 1.77-.033 3.398-.703 1.897-.781 5.672-2.2 8.395-3.656 1.905-1.018 2.74-2.366 2.74-4.18A4.56 4.56 0 0018.1 1H7.549A6.55 6.55 0 001 7.55c0 3.617 2.745 6.549 7.128 6.549z"), fill = SolidColor(Color(0xFF39594D)))
            addPath(addPathNodes("M9.912 18.61a4.387 4.387 0 012.705-4.052l3.323-1.38c3.361-1.394 7.06 1.076 7.06 4.715a5.104 5.104 0 01-5.105 5.104l-3.597-.001a4.386 4.386 0 01-4.386-4.387z"), fill = SolidColor(Color(0xFFD18EE2)))
            addPath(addPathNodes("M4.776 14.962A3.775 3.775 0 001 18.738v.489a3.776 3.776 0 007.551 0v-.49a3.775 3.775 0 00-3.775-3.775z"), fill = SolidColor(Color(0xFFFF7759)))
        }.build()
    }

    val BrandStepFun: ImageVector by lazy {
        brand(
            "BrandStepFun",
            0.3333f,
            0f,
            0f,
            SolidColor(Color(0xFF0D0D0D)),
            "M36 0a 36 36 0 1 1 0 72 a 36 36 0 0 1 0 -72 Zm-6 13h13v13H30V13Zm17 0h13v13H47V13ZM30 29h13v14H30V29ZM14 46h13v13H14V46Zm16 0h13v13H30V46Z",
        )
    }

    val BrandMCP: ImageVector by lazy {
        brand(
            "BrandMCP",
            1f,
            0f,
            0f,
            SolidColor(Color(0xFF15140F)),
            "M15.688 2.343a 2.588 2.588 0 0 0 -3.61 0 l-9.626 9.44a .863 .863 0 0 1 -1.203 0 a .823 .823 0 0 1 0 -1.18 l9.626-9.44a 4.313 4.313 0 0 1 6.016 0 a 4.116 4.116 0 0 1 1.204 3.54 a 4.3 4.3 0 0 1 3.609 1.18 l.05.05a 4.115 4.115 0 0 1 0 5.9 l-8.706 8.537a .274 .274 0 0 0 0 .393 l1.788 1.754a .823 .823 0 0 1 0 1.18 a .863 .863 0 0 1 -1.203 0 l-1.788-1.753a 1.92 1.92 0 0 1 0 -2.754 l8.706-8.538a 2.47 2.47 0 0 0 0 -3.54 l-.05-.049a 2.588 2.588 0 0 0 -3.607 -.003 l-7.172 7.034-.002.002-.098.097a .863 .863 0 0 1 -1.204 0 a .823 .823 0 0 1 0 -1.18 l7.273-7.133a 2.47 2.47 0 0 0 -.003 -3.537 z",
            "M14.485 4.703a .823 .823 0 0 0 0 -1.18 a .863 .863 0 0 0 -1.204 0 l-7.119 6.982a 4.115 4.115 0 0 0 0 5.9 a 4.314 4.314 0 0 0 6.016 0 l7.12-6.982a .823 .823 0 0 0 0 -1.18 a .863 .863 0 0 0 -1.204 0 l-7.119 6.982a 2.588 2.588 0 0 1 -3.61 0 a 2.47 2.47 0 0 1 0 -3.54 l7.12-6.982z",
        )
    }

    val BrandGitHub: ImageVector by lazy {
        brand(
            "BrandGitHub",
            1f,
            0f,
            0f,
            SolidColor(Color(0xFF15140F)),
            "M12 0c6.63 0 12 5.276 12 11.79-.001 5.067-3.29 9.567-8.175 11.187-.6.118-.825-.25-.825-.56 0-.398.015-1.665.015-3.242 0-1.105-.375-1.813-.81-2.181 2.67-.295 5.475-1.297 5.475-5.822 0-1.297-.465-2.344-1.23-3.169.12-.295.54-1.503-.12-3.125 0 0-1.005-.324-3.3 1.209a11.32 11.32 0 00-3-.398c-1.02 0-2.04.133-3 .398-2.295-1.518-3.3-1.209-3.3-1.209-.66 1.622-.24 2.83-.12 3.125-.765.825-1.23 1.887-1.23 3.169 0 4.51 2.79 5.527 5.46 5.822-.345.294-.66.81-.765 1.577-.69.31-2.415.81-3.495-.973-.225-.354-.9-1.223-1.845-1.209-1.005.015-.405.56.015.781.51.28 1.095 1.327 1.23 1.666.24.663 1.02 1.93 4.035 1.385 0 .988.015 1.916.015 2.196 0 .31-.225.664-.825.56C3.303 21.374-.003 16.867 0 11.791 0 5.276 5.37 0 12 0z",
        )
    }

    val BrandFigma: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandFigma",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(addPathNodes("M4 20a4 4 0 014-4h4v4a4 4 0 01-8 0z"), fill = SolidColor(Color(0xFF24CB71)))
            addPath(addPathNodes("M12 0v8h4a4 4 0 000-8h-4z"), fill = SolidColor(Color(0xFFFF7237)))
            addPath(addPathNodes("M15.967 16a 4 4 0 1 0 0 -8 a 4 4 0 0 0 0 8 z"), fill = SolidColor(Color(0xFF00B6FF)))
            addPath(addPathNodes("M4 4a4 4 0 004 4h4V0H8a4 4 0 00-4 4z"), fill = SolidColor(Color(0xFFFF3737)))
            addPath(addPathNodes("M4 12a4 4 0 004 4h4V8H8a4 4 0 00-4 4z"), fill = SolidColor(Color(0xFF874FFF)))
        }.build()
    }

    val BrandNotion: ImageVector by lazy {
        brand(
            "BrandNotion",
            1f,
            0f,
            0f,
            SolidColor(Color(0xFF15140F)),
            "M15.257.055l-13.31.98C.874 1.128.5 1.83.5 2.667v14.559c0 .654.233 1.213.794 1.96l3.129 4.06c.513.653.98.794 1.962.745l15.457-.932c1.307-.093 1.681-.7 1.681-1.727V4.954c0-.53-.21-.684-.829-1.135l-.106-.078L18.34.755c-1.027-.746-1.45-.84-3.083-.7zm-8.521 4.63c-1.263.086-1.549.105-2.266-.477L2.647 2.76c-.186-.187-.092-.42.375-.466l12.796-.933c1.074-.094 1.634.28 2.054.606l2.195 1.587c.093.047.326.326.047.326l-13.216.794-.162.01zM5.263 21.193V7.287c0-.606.187-.886.748-.933l15.176-.886c.515-.047.748.28.748.886v13.81c0 .609-.093 1.122-.934 1.168l-14.523.84c-.842.047-1.215-.232-1.215-.98zm14.338-13.16c.093.422 0 .842-.422.89l-.699.139v10.264c-.608.327-1.168.513-1.635.513-.747 0-.934-.232-1.495-.932l-4.576-7.185v6.952l1.448.327s0 .84-1.169.84l-3.221.186c-.094-.187 0-.654.327-.747l.84-.232V9.853L7.832 9.76c-.093-.42.14-1.026.794-1.073l3.456-.232 4.763 7.279v-6.44l-1.214-.14c-.094-.513.28-.887.747-.933l3.223-.187z",
        )
    }

    val BrandCloudflare: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandCloudflare",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(addPathNodes("M16.493 17.4c.135-.52.08-.983-.161-1.338-.215-.328-.592-.519-1.05-.519l-8.663-.109a.148.148 0 01-.135-.082c-.027-.054-.027-.109-.027-.163.027-.082.108-.164.189-.164l8.744-.11c1.05-.054 2.153-.9 2.556-1.937l.511-1.31c.027-.055.027-.11.027-.164C17.92 8.91 15.66 7 12.942 7c-2.503 0-4.628 1.638-5.381 3.903a2.432 2.432 0 00-1.803-.491c-1.21.109-2.153 1.092-2.287 2.32-.027.328 0 .628.054.9C1.56 13.688 0 15.326 0 17.319c0 .19.027.355.027.545 0 .082.08.137.161.137h15.983c.08 0 .188-.055.215-.164l.107-.437"), fill = SolidColor(Color(0xFFF38020)))
            addPath(addPathNodes("M19.238 11.75h-.242c-.054 0-.108.054-.135.109l-.35 1.2c-.134.52-.08.983.162 1.338.215.328.592.518 1.05.518l1.855.11c.054 0 .108.027.135.082.027.054.027.109.027.163-.027.082-.108.164-.188.164l-1.91.11c-1.05.054-2.153.9-2.557 1.937l-.134.355c-.027.055.026.137.107.137h6.592c.081 0 .162-.055.162-.137.107-.41.188-.846.188-1.31-.027-2.62-2.153-4.777-4.762-4.777"), fill = SolidColor(Color(0xFFFCAD32)))
        }.build()
    }

    val BrandExa: ImageVector by lazy {
        brand(
            "BrandExa",
            1f,
            0f,
            0f,
            SolidColor(Color(0xFF1F40ED)),
            "M3 0h19v1.791L13.892 12 22 22.209V24H3V0zm9.62 10.348l6.589-8.557H6.03l6.59 8.557zM5.138 3.935v7.17h5.52l-5.52-7.17zm5.52 8.96h-5.52v7.17l5.52-7.17zM6.03 22.21l6.59-8.557 6.589 8.557H6.03z",
        )
    }

    val BrandTavily: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandTavily",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(addPathNodes("M9.1.503l2.824 4.47a1.078 1.078 0 01-.911 1.655H9.858v6.692h-1.67V0c.35 0 .7.168.912.503z"), fill = SolidColor(Color(0xFF8FBCFA)))
            addPath(addPathNodes("M4.453 4.974L7.277.503A1.07 1.07 0 018.189 0v13.32a2.633 2.633 0 00-1.67.48V6.628H5.364c-.85 0-1.366-.936-.912-1.654z"), fill = SolidColor(Color(0xFF468BFF)))
            addPath(addPathNodes("M17.041 17.74h-7.028c.423-.457.67-1.049.7-1.67h12.956c0 .35-.168.7-.502.912l-4.472 2.823a1.078 1.078 0 01-1.654-.911v-1.155z"), fill = SolidColor(Color(0xFFFDBB11)))
            addPath(addPathNodes("M18.695 12.334l4.47 2.824c.336.212.503.562.503.912H10.713a2.65 2.65 0 00-.493-1.67h6.822v-1.154c0-.85.935-1.366 1.653-.912z"), fill = SolidColor(Color(0xFFF6D785)))
            addPath(addPathNodes("M4.394 19.605L.316 23.683a1.07 1.07 0 001 .29l5.158-1.165A1.078 1.078 0 007 20.994l-.816-.816 3.073-3.074a1.61 1.61 0 000-2.276l-.042-.043-4.82 4.82z"), fill = SolidColor(Color(0xFFFF9A9D)))
            addPath(addPathNodes("M3.822 17.817l3.073-3.074a1.61 1.61 0 012.277 0l.042.043-4.818 4.819-4.08 4.079a1.07 1.07 0 01-.289-1l1.165-5.158A1.078 1.078 0 013.006 17l.816.817z"), fill = SolidColor(Color(0xFFFE363B)))
        }.build()
    }

    val BrandFirecrawl: ImageVector by lazy {
        brand(
            "BrandFirecrawl",
            1f,
            0f,
            0f,
            SolidColor(Color(0xFFFF4D00)),
            "M18.183 7.67c-.939.278-1.647.905-2.166 1.586-.11.146-.343.036-.299-.143.993-4.058-.318-7.432-4.407-9.092a .272 .272 0 0 0 -.368 .317 C12.803 7.76 4.98 7.135 5.969 15.55a .17 .17 0 0 1 -.266 .159 c-.37-.265-.784-.817-1.068-1.205a .17 .17 0 0 0 -.302 .054 A 8.631 8.631 0 0 0 4 16.9 a 8.43 8.43 0 0 0 3.843 7.07 c.133.086.303-.038.258-.189a 4.533 4.533 0 0 1 -.133 -2.041 c.097-.637.32-1.244.694-1.797 1.283-1.914 3.854-3.763 3.443-6.273-.026-.16.162-.264.281-.155 1.812 1.645 2.17 3.858 1.873 5.844-.026.172.192.264.302.129.277-.345.615-.647.983-.875a .17 .17 0 0 1 .25 .088 c.204.592.508 1.148.796 1.704a 4.528 4.528 0 0 1 .307 3.375 a .17 .17 0 0 0 .257 .192 A 8.43 8.43 0 0 0 21 16.9 a 8.746 8.746 0 0 0 -.524 -2.98 c-.718-1.982-2.54-3.47-2.08-6.053a .17 .17 0 0 0 -.213 -.195 z",
        )
    }

    val BrandLinear: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandLinear",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(addPathNodes("M3.04 14.33a10 10 0 0 0 6.63 6.63L3.04 14.33Z"), fill = SolidColor(Color(0xFF5E6AD2)))
            addPath(addPathNodes("M2.15 10.67a10.02 10.02 0 0 0 11.18 11.18L2.15 10.67Z"), fill = SolidColor(Color(0xFF5E6AD2)))
            addPath(addPathNodes("M3.35 7.45L16.55 20.65a10.04 10.04 0 0 1-1.98 1.07L2.28 9.43a10.04 10.04 0 0 1 1.07-1.98Z"), fill = SolidColor(Color(0xFF5E6AD2)))
            addPath(addPathNodes("M4.88 5.25a10 10 0 0 1 13.87 13.87L4.88 5.25Z"), fill = SolidColor(Color(0xFF5E6AD2)))
        }.build()
    }

    val BrandSupabase: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandSupabase",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                addPathNodes("M13.35 21.38c-.57.72-1.72.33-1.74-.59l-.2-12.16h8.72c1.58 0 2.46 1.83 1.48 3.07l-8.26 9.68Z"),
                fill = SolidColor(Color(0xFF3ECF8E)),
            )
            addPath(
                addPathNodes("M10.65 2.62c.57-.72 1.72-.33 1.74.59l.08 12.16H3.87c-1.58 0-2.46-1.83-1.48-3.07l8.26-9.68Z"),
                fill = SolidColor(Color(0xFF249361)),
            )
        }.build()
    }

    val BrandAmap: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandAmap",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                addPathNodes("M12 2a 10 10 0 1 0 0 20 a 10 10 0 0 0 0 -20 Z"),
                fill = SolidColor(Color(0xFF0091FF)),
            )
            addPath(
                addPathNodes("M12 6.2L17.4 17.4 12 14.7 6.6 17.4 12 6.2Z"),
                fill = SolidColor(Color.White),
            )
        }.build()
    }

    val BrandBailian: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandBailian",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                addPathNodes("M12 2L14.8 9.2 22 12 14.8 14.8 12 22 9.2 14.8 2 12 9.2 9.2 12 2Z"),
                fill = SolidColor(Color(0xFF615CED)),
            )
            addPath(
                addPathNodes("M12 7.5L13.5 10.5 16.5 12 13.5 13.5 12 16.5 10.5 13.5 7.5 12 10.5 10.5 12 7.5Z"),
                fill = SolidColor(Color.White),
            )
        }.build()
    }

    val BrandContext7: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandContext7",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                addPathNodes("M5 2h14a3 3 0 0 1 3 3v14a3 3 0 0 1-3 3H5a3 3 0 0 1-3-3V5a3 3 0 0 1 3-3Z"),
                fill = SolidColor(Color(0xFF059669)),
            )
            addPath(
                addPathNodes("M10.4 9.3a2.7 2.7 0 0 0-4.1 2.35v.7a2.7 2.7 0 0 0 4.1 2.35M12.5 8.5h5.2l-3.1 7.2"),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    val BrandGmail: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandGmail",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Google Gmail 官方四色 M 信封
            addPath(addPathNodes("M2 6.8V18a2 2 0 0 0 2 2h2.5v-8.4L2 8.1Z"), fill = SolidColor(Color(0xFF4285F4)))
            addPath(addPathNodes("M17.5 11.6V20H20a2 2 0 0 0 2-2V8.1l-4.5 3.5Z"), fill = SolidColor(Color(0xFF34A853)))
            addPath(addPathNodes("M17.5 6.3v5.3L22 8.1V6.8a2.3 2.3 0 0 0-3.7-1.8l-.8.6Z"), fill = SolidColor(Color(0xFFFBBC05)))
            addPath(addPathNodes("M6.5 11.6V6.3L12 10.6l5.5-4.3v5.3L12 15.9l-5.5-4.3Z"), fill = SolidColor(Color(0xFFEA4335)))
            addPath(addPathNodes("M2 6.8v1.3l4.5 3.5V6.3l-.8-.6A2.3 2.3 0 0 0 2 6.8Z"), fill = SolidColor(Color(0xFFC5221F)))
        }.build()
    }

    val BrandOutlook: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandOutlook",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Microsoft Outlook 蓝信封与 O 徽章
            addPath(addPathNodes("M10 4h11a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H10V4Z"), fill = SolidColor(Color(0xFF0078D4)))
            addPath(addPathNodes("M10 9l6 4 6-4v2l-6 4-6-4V9Z"), fill = SolidColor(Color(0xFF50E6FF)))
            addPath(addPathNodes("M2 6.5A1.5 1.5 0 0 1 3.5 5h9A1.5 1.5 0 0 1 14 6.5v11a1.5 1.5 0 0 1-1.5 1.5h-9A1.5 1.5 0 0 1 2 17.5v-11Z"), fill = SolidColor(Color(0xFF0364B8)))
            addPath(
                addPathNodes("M8 8.7a 3.3 3.3 0 1 0 0 6.6 a 3.3 3.3 0 0 0 0 -6.6 Zm0 1.6a 1.7 1.7 0 1 1 0 3.4 a 1.7 1.7 0 0 1 0 -3.4 Z"),
                fill = SolidColor(Color.White),
                pathFillType = androidx.compose.ui.graphics.PathFillType.EvenOdd,
            )
        }.build()
    }

    val BrandDingTalk: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrandDingTalk",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                addPathNodes("M12 2a 10 10 0 1 0 0 20 a 10 10 0 0 0 0 -20 Z"),
                fill = SolidColor(Color(0xFF0089FF)),
            )
            addPath(
                addPathNodes("M17.2 8.2c-2.6 1.1-5.8 1.9-8.8 2.1l1.2 1.8 3.6-.8-2.3 2.5 2.4.3-1.2 4.1 5.3-5.8-2.4-.3 2.2-3.9Z"),
                fill = SolidColor(Color.White),
            )
        }.build()
    }

    // ─── Session-category glyphs (wider 32-scenario picker) ─────────────────
    // Added so the Edit Session sheet can offer the full scenario list from the
    // approved mock. Same 24 grid / 2.4 stroke as everything else.

    val Scale: ImageVector by lazy {
        mono(
            "Scale",
            "M12 3v18",
            "M7 21h10",
            "M3 7h2c2 0 5-1 7-2 2 1 5 2 7 2h2",
            "m16 16 3-8 3 8c-.87.65-1.92 1-3 1s-2.13-.35-3-1Z",
            "m2 16 3-8 3 8c-.87.65-1.92 1-3 1s-2.13-.35-3-1Z",
        )
    }

    val MedicalCross: ImageVector by lazy {
        mono("MedicalCross", "M10.2 4.8h3.6v5.4h5.4v3.6h-5.4v5.4h-3.6v-5.4H4.8v-3.6h5.4Z")
    }

    val Check: ImageVector by lazy {
        mono("Check", "m5 12.6 4.6 4.6L19 6.8")
    }

    val Dumbbell: ImageVector by lazy {
        mono(
            "Dumbbell",
            "M6.6 9v6",
            "M3.8 10.4v3.2",
            "M17.4 9v6",
            "M20.2 10.4v3.2",
            "M6.6 12h10.8",
        )
    }

    val Utensils: ImageVector by lazy {
        mono(
            "Utensils",
            "M7.6 3.6v6.2a2 2 0 0 0 4 0V3.6",
            "M9.6 9.6v10.8",
            "M16.8 3.6c1.8 0 2.8 2 2.8 4.4s-1 3.6-2.8 3.6v8.8",
        )
    }

    val ShoppingBag: ImageVector by lazy {
        mono(
            "ShoppingBag",
            "M5.2 7.8h13.6l-1 12.2a1.6 1.6 0 0 1-1.6 1.4H7.8a1.6 1.6 0 0 1-1.6-1.4Z",
            "M8.8 10V6.6a3.2 3.2 0 0 1 6.4 0V10",
        )
    }

    val PawPrint: ImageVector by lazy {
        mono(
            "PawPrint",
            "M5.5,8.4a1.9,1.9 0 1,0 3.8,0a1.9,1.9 0 1,0 -3.8,0",
            "M10.1,6.4a1.9,1.9 0 1,0 3.8,0a1.9,1.9 0 1,0 -3.8,0",
            "M14.7,8.4a1.9,1.9 0 1,0 3.8,0a1.9,1.9 0 1,0 -3.8,0",
            "M12 11.6c3 0 5.2 2 5.2 4.4 0 1.6-1.2 2.6-2.8 2.4-1-.2-1.6-.6-2.4-.6s-1.4.4-2.4.6c-1.6.2-2.8-.8-2.8-2.4 0-2.4 2.2-4.4 5.2-4.4Z",
        )
    }

    // ── session categories & row actions ─────────────────────────────────────
    // Added when the icon picker was rebuilt: the 32 category glyphs were
    // re-chosen against a reference set, and these are the ones the app did not
    // already carry. Same 24 grid / 2.4 stroke as everything above.

    val PenLine: ImageVector by lazy {
        mono(
            "PenLine",
            "M12 20h9",
            "M16.4 3.6a1 1 0 0 1 3 3L7.4 18.6a2 2 0 0 1-.9.5l-2.9.9a.5.5 0 0 1-.6-.6l.9-2.9a2 2 0 0 1 .5-.9Z",
        )
    }

    val SquarePen: ImageVector by lazy {
        mono(
            "SquarePen",
            "M12 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7",
            "M18.4 2.6a1 1 0 0 1 3 3l-9 9a2 2 0 0 1-.9.5l-2.9.9a.5.5 0 0 1-.6-.6l.8-2.9a2 2 0 0 1 .5-.8Z",
        )
    }

    val RotateCcw: ImageVector by lazy {
        mono(
            "RotateCcw",
            "M3 12a 9 9 0 1 0 9 -9 a 9.8 9.8 0 0 0 -6.7 2.7 L3 8",
            "M3 3v5h5",
        )
    }

    val Upload: ImageVector by lazy {
        mono(
            "Upload",
            "M12 3v12",
            "m17 8-5-5-5 5",
            "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
        )
    }

    val Film: ImageVector by lazy {
        mono(
            "Film",
            "M5,3h14a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-14a2,2 0 0,1 2,-2Z",
            "M7 3v18",
            "M17 3v18",
            "M3 7.5h4",
            "M17 7.5h4",
            "M3 16.5h4",
            "M17 16.5h4",
            "M3 12h18",
        )
    }

    val Database: ImageVector by lazy {
        mono(
            "Database",
            "M21,5a9,3 0 1,0 -18,0a9,3 0 1,0 18,0",
            "M3 5v14a9 3 0 0 0 18 0V5",
            "M3 12a9 3 0 0 0 18 0",
        )
    }

    val Sigma: ImageVector by lazy { mono("Sigma", "M18 7V4H6l6 8-6 8h12v-3") }

    val CurrencyYen: ImageVector by lazy {
        mono(
            "CurrencyYen",
            "M12 9.5V21",
            "m6 3 6 6.5",
            "m18 3-6 6.5",
            "M6 15h12",
            "M6 18h12",
        )
    }

    val Briefcase: ImageVector by lazy {
        mono(
            "Briefcase",
            "M5,7h14a2,2 0 0,1 2,2v9a2,2 0 0,1 -2,2h-14a2,2 0 0,1 -2,-2v-9a2,2 0 0,1 2,-2Z",
            "M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16",
        )
    }

    val BookOpen: ImageVector by lazy {
        mono(
            "BookOpen",
            "M12 7v14",
            "M3 18a 1 1 0 0 1 -1 -1 V4a 1 1 0 0 1 1 -1 h5a 4 4 0 0 1 4 4 a 4 4 0 0 1 4 -4 h5a 1 1 0 0 1 1 1 v13a 1 1 0 0 1 -1 1 h-6a 3 3 0 0 0 -3 3 a 3 3 0 0 0 -3 -3 z",
        )
    }

    val HelpCircle: ImageVector by lazy {
        mono(
            "HelpCircle",
            "M12,22a10,10 0 1,0 0,-20a10,10 0 1,0 0,20Z",
            "M9.1 9a3 3 0 0 1 5.8 1c0 2-3 2-3 3",
            "M12 17h.01",
        )
    }

    val Armchair: ImageVector by lazy {
        mono(
            "Armchair",
            "M19 9V6a2 2 0 0 0-2-2H7a2 2 0 0 0-2 2v3",
            "M3 16a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-5a2 2 0 0 0-4 0v1.5a.5.5 0 0 1-.5.5h-9a.5.5 0 0 1-.5-.5V11a2 2 0 0 0-4 0Z",
            "M5 18v2",
            "M19 18v2",
        )
    }

    val Workflow: ImageVector by lazy {
        mono(
            "Workflow",
            "M5,3h4a2,2 0 0,1 2,2v4a2,2 0 0,1 -2,2h-4a2,2 0 0,1 -2,-2v-4a2,2 0 0,1 2,-2Z",
            "M7 11v4a2 2 0 0 0 2 2h4",
            "M15 13h4a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2Z",
        )
    }

    val Unplug: ImageVector by lazy {
        mono(
            "Unplug",
            "m19 5 3-3",
            "m2 22 3-3",
            "M6.3 20.3a2.4 2.4 0 0 0 3.4 0L12 18l-6-6-2.3 2.3a2.4 2.4 0 0 0 0 3.4Z",
            "M7.5 13.5 10 11",
            "M10.5 16.5 13 14",
            "m12 6 6 6 2.3-2.3a2.4 2.4 0 0 0 0-3.4l-2.6-2.6a2.4 2.4 0 0 0-3.4 0Z",
        )
    }

    val BrandTrae: ImageVector by lazy {
        ImageVector.Builder("BrandTrae", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M4 5h16v3.5h-6.2V19h-3.6V8.5H4V5z"),
                fill = SolidColor(Color(0xFF00C48C)),
            )
            addPath(
                pathData = addPathNodes("M16.5 13.5l3.5 2.5-3.5 2.5v-5z"),
                fill = SolidColor(Color(0xFF10B981)),
            )
        }.build()
    }

    val BrandLoomy: ImageVector by lazy {
        ImageVector.Builder("BrandLoomy", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20zm-3 5.5h2.8v7.2h4.7v2.8H9v-10z"),
                fill = SolidColor(Color(0xFF7C3AED)),
                pathFillType = androidx.compose.ui.graphics.PathFillType.EvenOdd,
            )
        }.build()
    }

    val BrandWorkBuddy: ImageVector by lazy {
        ImageVector.Builder("BrandWorkBuddy", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M3.5 6h3.2l2.3 8.2L11.4 7h1.2l2.4 7.2L17.3 6h3.2l-3.7 12h-2.8L12 11.4 10 18H7.2L3.5 6z"),
                fill = SolidColor(Color(0xFF0052D9)),
            )
        }.build()
    }

    val BrandRaccoon: ImageVector by lazy {
        ImageVector.Builder("BrandRaccoon", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M4 7l3.5-3 2.5 2.5h4L16.5 4 20 7v6.5c0 4.2-3.6 7-8 7s-8-2.8-8-7V7z"),
                fill = SolidColor(Color(0xFF2563EB)),
            )
            addPath(
                pathData = addPathNodes("M7.5 11.5a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0zm6 0a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0z"),
                fill = SolidColor(Color.White),
            )
        }.build()
    }

    val BrandKiro: ImageVector by lazy {
        ImageVector.Builder("BrandKiro", 24.dp, 24.dp, 48f, 48f).apply {
            addPath(
                pathData = addPathNodes("M24,6 C14.06,6 8,12.5 8,22 L8,40 L14,35 L19,40 L24,35 L29,40 L34,35 L40,40 L40,22 C40,12.5 33.94,6 24,6 Z"),
                fill = SolidColor(Color(0xFF7C3AED)),
            )
            addPath(
                pathData = addPathNodes("M18,20 a2.5,3 0 1,0 5,0 a2.5,3 0 1,0 -5,0 Z M25,20 a2.5,3 0 1,0 5,0 a2.5,3 0 1,0 -5,0 Z"),
                fill = SolidColor(Color.White),
            )
        }.build()
    }

    val BrandTodayAI: ImageVector by lazy {
        ImageVector.Builder("BrandTodayAI", 24.dp, 24.dp, 108f, 108f).apply {
            addPath(
                pathData = addPathNodes("M54,44.76 L54,63.24 M44.76,54 L63.24,54 M47.4,47.4 L60.6,60.6 M60.6,47.4 L47.4,60.6"),
                stroke = SolidColor(Color(0xFFFB8B20)),
                strokeLineWidth = 3.6f,
                strokeLineCap = StrokeCap.Round,
            )
            addPath(
                pathData = addPathNodes("M62.36,28.04 C60.97,27.67 57.04,25.36 54.00,25.84 C50.96,26.32 45.93,27.86 44.10,30.90 C42.27,33.94 44.36,40.91 43.00,44.10 C41.64,47.29 37.13,49.05 35.96,50.04"),
                stroke = SolidColor(Color(0xFF111111)),
                strokeLineWidth = 3.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M47.40,36.40 C48.57,36.77 51.14,39.26 54.44,38.60 C57.74,37.94 63.42,32.62 67.20,32.44 C70.98,32.26 74.83,33.91 77.10,37.50 C79.37,41.09 81.02,48.39 80.84,54.00 C80.66,59.61 77.83,67.57 76.00,71.16 C74.17,74.75 70.87,74.83 69.84,75.56"),
                stroke = SolidColor(Color(0xFF111111)),
                strokeLineWidth = 3.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M45.64,79.96 C47.03,80.33 50.96,82.64 54.00,82.16 C57.04,81.68 62.07,80.14 63.90,77.10 C65.73,74.06 63.64,67.09 65.00,63.90 C66.36,60.71 70.87,58.95 72.04,57.96"),
                stroke = SolidColor(Color(0xFF111111)),
                strokeLineWidth = 3.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M60.60,71.60 C59.43,71.23 56.86,68.74 53.56,69.40 C50.26,70.06 44.58,75.38 40.80,75.56 C37.02,75.74 33.17,74.09 30.90,70.50 C28.63,66.91 26.98,59.61 27.16,54.00 C27.34,48.39 30.17,40.43 32.00,36.84 C33.83,33.25 37.13,33.17 38.16,32.44"),
                stroke = SolidColor(Color(0xFF111111)),
                strokeLineWidth = 3.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
}
