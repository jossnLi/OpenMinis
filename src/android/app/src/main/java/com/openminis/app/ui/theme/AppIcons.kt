package com.openminis.app.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
        fill: Brush,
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
        brand("BrandOpenAI", 1.4414f, -2.4216f, -2.4144f, SolidColor(Color(0xFF10A37F)),
            "M11.248 18.25q-.825 0-1.568-.314a4.3 4.3 0 0 1-1.32-.874 4 4 0 0 1-1.304.214 4 4 0 0 1-2.046-.544 4.27 4.27 0 0 1-1.518-1.485 4 4 0 0 1-.56-2.095q0-.48.131-1.04A4.4 4.4 0 0 1 2.04 10.71a4.07 4.07 0 0 1 .017-3.4 4.2 4.2 0 0 1 1.056-1.418 3.8 3.8 0 0 1 1.6-.842 3.9 3.9 0 0 1 .76-1.683q.593-.759 1.451-1.188a4.04 4.04 0 0 1 1.832-.429q.825 0 1.567.313.742.314 1.32.875a4 4 0 0 1 1.304-.215q1.106 0 2.046.545a4.14 4.14 0 0 1 1.501 1.485q.578.941.578 2.095 0 .48-.132 1.04.66.61 1.023 1.419.363.792.363 1.666 0 .892-.38 1.717a4.3 4.3 0 0 1-1.072 1.435 3.8 3.8 0 0 1-1.584.825 3.8 3.8 0 0 1-.775 1.683 4.06 4.06 0 0 1-1.436 1.188 4.04 4.04 0 0 1-1.832.429m-4.076-2.062q.825 0 1.435-.347l3.103-1.782a.36.36 0 0 0 .164-.313v-1.42L7.881 14.62a.67.67 0 0 1-.726 0l-3.118-1.798a.5.5 0 0 1-.017.115v.198q0 .841.396 1.551.413.693 1.139 1.089a3.2 3.2 0 0 0 1.617.412m.165-2.69a.4.4 0 0 0 .181.05q.083 0 .165-.05l1.238-.71-3.977-2.31a.7.7 0 0 1-.363-.643v-3.58q-.825.362-1.32 1.122a2.9 2.9 0 0 0-.495 1.65q0 .809.413 1.55.412.743 1.072 1.123zm3.91 3.663q.875 0 1.585-.396a2.96 2.96 0 0 0 1.534-2.64v-3.564a.32.32 0 0 0-.165-.297l-1.254-.726v4.604a.7.7 0 0 1-.363.643l-3.119 1.799a3 3 0 0 0 1.783.577m.627-6.039V8.878L10.01 7.822 8.129 8.878v2.244l1.881 1.056zM7.057 5.859a.7.7 0 0 1 .363-.644l3.119-1.798a3 3 0 0 0-1.782-.578q-.874 0-1.584.396A2.96 2.96 0 0 0 6.05 4.324a3.07 3.07 0 0 0-.396 1.551v3.547q0 .199.165.314l1.237.726zm8.383 7.887q.825-.364 1.303-1.123.495-.758.495-1.65a3.15 3.15 0 0 0-.412-1.55q-.413-.743-1.073-1.123l-3.086-1.782q-.099-.065-.181-.049a.3.3 0 0 0-.165.05l-1.238.692 3.993 2.327a.6.6 0 0 1 .264.264.64.64 0 0 1 .1.363zm-3.317-8.382a.63.63 0 0 1 .726 0l3.135 1.831v-.297q0-.792-.396-1.501a2.86 2.86 0 0 0-1.105-1.155q-.71-.43-1.65-.43-.825 0-1.436.347L8.294 5.941a.36.36 0 0 0-.165.314v1.418z",
        )
    }

    val BrandAnthropic: ImageVector by lazy {
        brand("BrandAnthropic", 1f, 0f, 0f, SolidColor(Color(0xFFD97757)),
            "M17.3041 3.541h-3.6718l6.696 16.918H24Zm-10.6082 0L0 20.459h3.7442l1.3693-3.5527h7.0052l1.3693 3.5528h3.7442L10.5363 3.5409Zm-.3712 10.2232 2.2914-5.9456 2.2914 5.9456Z",
        )
    }

    val BrandGemini: ImageVector by lazy {
        val sparklePath = addPathNodes(
            "M11.04 19.32Q12 21.51 12 24q0-2.49.93-4.68.96-2.19 2.58-3.81t3.81-2.55Q21.51 12 24 12q-2.49 0-4.68-.93a12.3 12.3 0 0 1-3.81-2.58 12.3 12.3 0 0 1-2.58-3.81Q12 2.49 12 0q0 2.49-.96 4.68-.93 2.19-2.55 3.81a12.3 12.3 0 0 1-3.81 2.58Q2.49 12 0 12q2.49 0 4.68.96 2.19.93 3.81 2.55t2.55 3.81",
        )
        val quadRect = addPathNodes("M0,0 H24 V24 H0 Z")
        ImageVector.Builder(
            name = "BrandGemini",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addGroup(clipPathData = sparklePath)
            // 主体底色：Google 蓝
            addPath(
                pathData = quadRect,
                fill = Brush.linearGradient(
                    colors = listOf(Color(0xFF4285F4), Color(0xFF1A73E8)),
                    start = Offset(4f, 4f),
                    end = Offset(22f, 20f),
                ),
            )
            // 上尖角：Google 红
            addPath(
                pathData = quadRect,
                fill = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFEA4335),
                        Color(0xFFEA4335).copy(alpha = 0.78f),
                        Color.Transparent,
                    ),
                    center = Offset(11.4f, 2.2f),
                    radius = 11.2f,
                ),
            )
            // 左尖角：Google 黄
            addPath(
                pathData = quadRect,
                fill = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFBBC04),
                        Color(0xFFFBBC04).copy(alpha = 0.85f),
                        Color.Transparent,
                    ),
                    center = Offset(2.0f, 12.0f),
                    radius = 11.0f,
                ),
            )
            // 下尖角：Google 绿
            addPath(
                pathData = quadRect,
                fill = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF34A853),
                        Color(0xFF34A853).copy(alpha = 0.8f),
                        Color.Transparent,
                    ),
                    center = Offset(11.4f, 21.8f),
                    radius = 11.2f,
                ),
            )
            // 右侧与中心补强：确保右尖角与中心呈现通透 Google 蓝
            addPath(
                pathData = quadRect,
                fill = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2B7DE9).copy(alpha = 0.92f),
                        Color(0xFF4285F4).copy(alpha = 0.55f),
                        Color.Transparent,
                    ),
                    center = Offset(18.5f, 12.0f),
                    radius = 11.5f,
                ),
            )
        }.build()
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
        brand("BrandKimi", 1f, 0f, 0f, SolidColor(Color(0xFF0D0D0D)),
            "M21.765.351C22.998.351 24 1.353 24 2.586S22.998 4.82 21.765 4.82h-1.974c-.15 0-.26-.12-.26-.26V2.586A2.237 2.237 0 0 1 21.765.35M9.41 13.388l8.447-8.377c.16-.16.07-.471-.14-.471h-4.55s-.1.02-.14.06l-9.099 9.029c-.14.14-.35.02-.35-.21V4.81c0-.15-.1-.27-.221-.27H.22c-.12 0-.22.12-.22.27v18.57c0 .15.1.27.22.27h3.137c.12 0 .22-.12.22-.27v-3.79c0-.08.03-.16.08-.21l2.826-2.796c.07-.07.16-.08.241-.03l7.546 5.551a8.9 8.9 0 0 0 4.018 1.493c.12.01.23-.11.23-.27V19.76c0-.14-.08-.25-.19-.26a5.8 5.8 0 0 1-2.355-.942l-6.533-4.73c-.14-.09-.15-.32-.03-.441",
        )
    }

    val BrandOpenRouter: ImageVector by lazy {
        brand("BrandOpenRouter", 1f, 0f, 0f, SolidColor(Color(0xFF6467F2)),
            "M16.778 1.844v1.919q-.569-.026-1.138-.032-.708-.008-1.415.037c-1.93.126-4.023.728-6.149 2.237-2.911 2.066-2.731 1.95-4.14 2.75-.396.223-1.342.574-2.185.798-.841.225-1.753.333-1.751.333v4.229s.768.108 1.61.333c.842.224 1.789.575 2.185.799 1.41.798 1.228.683 4.14 2.75 2.126 1.509 4.22 2.11 6.148 2.236.88.058 1.716.041 2.555.005v1.918l7.222-4.168-7.222-4.17v2.176c-.86.038-1.611.065-2.278.021-1.364-.09-2.417-.357-3.979-1.465-2.244-1.593-2.866-2.027-3.68-2.508.889-.518 1.449-.906 3.822-2.59 1.56-1.109 2.614-1.377 3.978-1.466.667-.044 1.418-.017 2.278.02v2.176L24 6.014Z",
        )
    }

    val BrandCopilot: ImageVector by lazy {
        brand("BrandCopilot", 1f, 0f, 0f, SolidColor(Color(0xFF6E5494)),
            "M23.922 16.997C23.061 18.492 18.063 22.02 12 22.02 5.937 22.02.939 18.492.078 16.997A.641.641 0 0 1 0 16.741v-2.869a.883.883 0 0 1 .053-.22c.372-.935 1.347-2.292 2.605-2.656.167-.429.414-1.055.644-1.517a10.098 10.098 0 0 1-.052-1.086c0-1.331.282-2.499 1.132-3.368.397-.406.89-.717 1.474-.952C7.255 2.937 9.248 1.98 11.978 1.98c2.731 0 4.767.957 6.166 2.093.584.235 1.077.546 1.474.952.85.869 1.132 2.037 1.132 3.368 0 .368-.014.733-.052 1.086.23.462.477 1.088.644 1.517 1.258.364 2.233 1.721 2.605 2.656a.841.841 0 0 1 .053.22v2.869a.641.641 0 0 1-.078.256Zm-11.75-5.992h-.344a4.359 4.359 0 0 1-.355.508c-.77.947-1.918 1.492-3.508 1.492-1.725 0-2.989-.359-3.782-1.259a2.137 2.137 0 0 1-.085-.104L4 11.746v6.585c1.435.779 4.514 2.179 8 2.179 3.486 0 6.565-1.4 8-2.179v-6.585l-.098-.104s-.033.045-.085.104c-.793.9-2.057 1.259-3.782 1.259-1.59 0-2.738-.545-3.508-1.492a4.359 4.359 0 0 1-.355-.508Zm2.328 3.25c.549 0 1 .451 1 1v2c0 .549-.451 1-1 1-.549 0-1-.451-1-1v-2c0-.549.451-1 1-1Zm-5 0c.549 0 1 .451 1 1v2c0 .549-.451 1-1 1-.549 0-1-.451-1-1v-2c0-.549.451-1 1-1Zm3.313-6.185c.136 1.057.403 1.913.878 2.497.442.544 1.134.938 2.344.938 1.573 0 2.292-.337 2.657-.751.384-.435.558-1.15.558-2.361 0-1.14-.243-1.847-.705-2.319-.477-.488-1.319-.862-2.824-1.025-1.487-.161-2.192.138-2.533.529-.269.307-.437.808-.438 1.578v.021c0 .265.021.562.063.893Zm-1.626 0c.042-.331.063-.628.063-.894v-.02c-.001-.77-.169-1.271-.438-1.578-.341-.391-1.046-.69-2.533-.529-1.505.163-2.347.537-2.824 1.025-.462.472-.705 1.179-.705 2.319 0 1.211.175 1.926.558 2.361.365.414 1.084.751 2.657.751 1.21 0 1.902-.394 2.344-.938.475-.584.742-1.44.878-2.497Z",
        )
    }

    val BrandOllama: ImageVector by lazy {
        brand("BrandOllama", 1f, 0f, 0f, SolidColor(Color(0xFF0D0D0D)),
            "M16.361 10.26a.894.894 0 0 0-.558.47l-.072.148.001.207c0 .193.004.217.059.353.076.193.152.312.291.448.24.238.51.3.872.205a.86.86 0 0 0 .517-.436.752.752 0 0 0 .08-.498c-.064-.453-.33-.782-.724-.897a1.06 1.06 0 0 0-.466 0zm-9.203.005c-.305.096-.533.32-.65.639a1.187 1.187 0 0 0-.06.52c.057.309.31.59.598.667.362.095.632.033.872-.205.14-.136.215-.255.291-.448.055-.136.059-.16.059-.353l.001-.207-.072-.148a.894.894 0 0 0-.565-.472 1.02 1.02 0 0 0-.474.007Zm4.184 2c-.131.071-.223.25-.195.383.031.143.157.288.353.407.105.063.112.072.117.136.004.038-.01.146-.029.243-.02.094-.036.194-.036.222.002.074.07.195.143.253.064.052.076.054.255.059.164.005.198.001.264-.03.169-.082.212-.234.15-.525-.052-.243-.042-.28.087-.355.137-.08.281-.219.324-.314a.365.365 0 0 0-.175-.48.394.394 0 0 0-.181-.033c-.126 0-.207.03-.355.124l-.085.053-.053-.032c-.219-.13-.259-.145-.391-.143a.396.396 0 0 0-.193.032zm.39-2.195c-.373.036-.475.05-.654.086-.291.06-.68.195-.951.328-.94.46-1.589 1.226-1.787 2.114-.04.176-.045.234-.045.53 0 .294.005.357.043.524.264 1.16 1.332 2.017 2.714 2.173.3.033 1.596.033 1.896 0 1.11-.125 2.064-.727 2.493-1.571.114-.226.169-.372.22-.602.039-.167.044-.23.044-.523 0-.297-.005-.355-.045-.531-.288-1.29-1.539-2.304-3.072-2.497a6.873 6.873 0 0 0-.855-.031zm.645.937a3.283 3.283 0 0 1 1.44.514c.223.148.537.458.671.662.166.251.26.508.303.82.02.143.01.251-.043.482-.08.345-.332.705-.672.957a3.115 3.115 0 0 1-.689.348c-.382.122-.632.144-1.525.138-.582-.006-.686-.01-.853-.042-.57-.107-1.022-.334-1.35-.68-.264-.28-.385-.535-.45-.946-.03-.192.025-.509.137-.776.136-.326.488-.73.836-.963.403-.269.934-.46 1.422-.512.187-.02.586-.02.773-.002zm-5.503-11a1.653 1.653 0 0 0-.683.298C5.617.74 5.173 1.666 4.985 2.819c-.07.436-.119 1.04-.119 1.503 0 .544.064 1.24.155 1.721.02.107.031.202.023.208a8.12 8.12 0 0 1-.187.152 5.324 5.324 0 0 0-.949 1.02 5.49 5.49 0 0 0-.94 2.339 6.625 6.625 0 0 0-.023 1.357c.091.78.325 1.438.727 2.04l.13.195-.037.064c-.269.452-.498 1.105-.605 1.732-.084.496-.095.629-.095 1.294 0 .67.009.803.088 1.266.095.555.288 1.143.503 1.534.071.128.243.393.264.407.007.003-.014.067-.046.141a7.405 7.405 0 0 0-.548 1.873c-.062.417-.071.552-.071.991 0 .56.031.832.148 1.279L3.42 24h1.478l-.05-.091c-.297-.552-.325-1.575-.068-2.597.117-.472.25-.819.498-1.296l.148-.29v-.177c0-.165-.003-.184-.057-.293a.915.915 0 0 0-.194-.25 1.74 1.74 0 0 1-.385-.543c-.424-.92-.506-2.286-.208-3.451.124-.486.329-.918.544-1.154a.787.787 0 0 0 .223-.531c0-.195-.07-.355-.224-.522a3.136 3.136 0 0 1-.817-1.729c-.14-.96.114-2.005.69-2.834.563-.814 1.353-1.336 2.237-1.475.199-.033.57-.028.776.01.226.04.367.028.512-.041.179-.085.268-.19.374-.431.093-.215.165-.333.36-.576.234-.29.46-.489.822-.729.413-.27.884-.467 1.352-.561.17-.035.25-.04.569-.04.319 0 .398.005.569.04a4.07 4.07 0 0 1 1.914.997c.117.109.398.457.488.602.034.057.095.177.132.267.105.241.195.346.374.43.14.068.286.082.503.045.343-.058.607-.053.943.016 1.144.23 2.14 1.173 2.581 2.437.385 1.108.276 2.267-.296 3.153-.097.15-.193.27-.333.419-.301.322-.301.722-.001 1.053.493.539.801 1.866.708 3.036-.062.772-.26 1.463-.533 1.854a2.096 2.096 0 0 1-.224.258.916.916 0 0 0-.194.25c-.054.109-.057.128-.057.293v.178l.148.29c.248.476.38.823.498 1.295.253 1.008.231 2.01-.059 2.581a.845.845 0 0 0-.044.098c0 .006.329.009.732.009h.73l.02-.074.036-.134c.019-.076.057-.3.088-.516.029-.217.029-1.016 0-1.258-.11-.875-.295-1.57-.597-2.226-.032-.074-.053-.138-.046-.141.008-.005.057-.074.108-.152.376-.569.607-1.284.724-2.228.031-.26.031-1.378 0-1.628-.083-.645-.182-1.082-.348-1.525a6.083 6.083 0 0 0-.329-.7l-.038-.064.131-.194c.402-.604.636-1.262.727-2.04a6.625 6.625 0 0 0-.024-1.358 5.512 5.512 0 0 0-.939-2.339 5.325 5.325 0 0 0-.95-1.02 8.097 8.097 0 0 1-.186-.152.692.692 0 0 1 .023-.208c.208-1.087.201-2.443-.017-3.503-.19-.924-.535-1.658-.98-2.082-.354-.338-.716-.482-1.15-.455-.996.059-1.8 1.205-2.116 3.01a6.805 6.805 0 0 0-.097.726c0 .036-.007.066-.015.066a.96.96 0 0 1-.149-.078A4.857 4.857 0 0 0 12 3.03c-.832 0-1.687.243-2.456.698a.958.958 0 0 1-.148.078c-.008 0-.015-.03-.015-.066a6.71 6.71 0 0 0-.097-.725C8.997 1.392 8.337.319 7.46.048a2.096 2.096 0 0 0-.585-.041Zm.293 1.402c.248.197.523.759.682 1.388.03.113.06.244.069.292.007.047.026.152.041.233.067.365.098.76.102 1.24l.002.475-.12.175-.118.178h-.278c-.324 0-.646.041-.954.124l-.238.06c-.033.007-.038-.003-.057-.144a8.438 8.438 0 0 1 .016-2.323c.124-.788.413-1.501.696-1.711.067-.05.079-.049.157.013zm9.825-.012c.17.126.358.46.498.888.28.854.36 2.028.212 3.145-.019.14-.024.151-.057.144l-.238-.06a3.693 3.693 0 0 0-.954-.124h-.278l-.119-.178-.119-.175.002-.474c.004-.669.066-1.19.214-1.772.157-.623.434-1.185.68-1.382.078-.062.09-.063.159-.012z",
        )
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
            "M3 12a9 9 0 1 0 9-9 9.8 9.8 0 0 0-6.7 2.7L3 8",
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
            "M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3z",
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
}
