package com.bspblueprint.naal.ui

/** The colours of one Tamil month, as CSS colours or gradients from the design page. */
data class Look(
    val bg: String,
    val ink: String,
    val card: String,
    val cardText: String,
    val title: String,
    val numberTile: String,
    val number: String,
    val word: String,
    val wordText: String,
    val wordTitle: String,
    val button: String,
    val iconBack: String,
    val iconInk: String,
    val panel: String,
    val panelText: String,
    val tab: String,
    val tabText: String,
    val bar: String,
    val rings: Boolean,
)

/** True black, which an AMOLED screen shows by switching the light off. The street keeps its colors. */
val BlackLook = Look("#000000", "#ffffff", "linear-gradient(#121212,#050505)", "#e9e6df", "#ffd36e", "none", "#ffd36e", "#121212", "#e9e6df", "#ffd36e", "#242424", "linear-gradient(#242424,#121212)", "#ffe2a0", "#000000", "#ffffff", "#4a3708", "#ffd97a", "", false)

/** The colors for a month: its own, or black when the black theme is on. */
fun lookOf(month: Int, black: Boolean): Look = if (black) BlackLook else Looks[month]

val Looks = listOf(
    // Chithirai
    Look("linear-gradient(#fdf4dc,#f6dfa8)", "#6b1a14", "linear-gradient(#fffaf0,#fdf0d6)", "#4a2416", "#8f1d1a", "linear-gradient(145deg,#fbdc8a,#e3a232)", "#b3231c", "#fff9ec", "#4a2416", "#8f1d1a", "#fdf0d2", "linear-gradient(#fbe6ae,#ecb95a)", "#8a2a14", "#f3dcab", "#5a2212", "#8f1d1a", "#ffe2a0", "linear-gradient(#d2392c,#9c1c18)", true),
    // Vaikasi
    Look("linear-gradient(#f8dc98,#eebf66)", "#552008", "linear-gradient(#fff8e6,#fbe8bf)", "#5a2a10", "#b34a16", "none", "#b3451a", "#fff5de", "#5a2a10", "#8a3410", "#fce6b8", "linear-gradient(#f0a04a,#c2601f)", "#fff3dc", "#8a4f22", "#fff3dc", "#6e3812", "#ffd98a", "linear-gradient(#e0602c,#a83c14)", true),
    // Aani
    Look("linear-gradient(#0f3529,#1a4b3a)", "#fff", "linear-gradient(#1f5140,#153d30)", "#dfeee2", "#f6cd68", "linear-gradient(#c9302a 20%,#fff8ea 20%)", "#b3231c", "#153d30", "#dfeee2", "#f6cd68", "#28604b", "linear-gradient(#2f7059,#174636)", "#ffe2a0", "#1b4234", "#fff", "#10352a", "#f6cd68", "", false),
    // Aadi
    Look("linear-gradient(#fdf5de,#f8e4b6)", "#6b1a14", "linear-gradient(#b81a1e,#8a0d15)", "#ffeccb", "#ffd97a", "none", "#ffd97a", "#fff8e6", "#4a2416", "#8a1016", "#fbe9bd", "linear-gradient(#c3262a,#8a0d15)", "#ffe2a0", "#4f5a3a", "#fff", "#8a0d15", "#ffd97a", "", false),
    // Aavani
    Look("linear-gradient(#cfeae8,#fdf3d6)", "#1d2a33", "linear-gradient(#fffdf4,#fdf0cf)", "#33291c", "#17636b", "linear-gradient(160deg,#eeae33,#1f8a93)", "#fff", "#fffdf6", "#33291c", "#17636b", "#fdedc2", "linear-gradient(#2a9aa3,#146069)", "#fff3d0", "#5d6b45", "#fff", "#17636b", "#ffe9b0", "linear-gradient(#2a9aa3,#17636b)", true),
    // Purattasi
    Look("linear-gradient(#1f1850,#30256a)", "#fff", "linear-gradient(#3a2d7c,#271d5a)", "#e8e2ff", "#f8ce66", "linear-gradient(145deg,#fbe08c,#c98f2a)", "#33206b", "#2a2062", "#e8e2ff", "#f8ce66", "#43378c", "linear-gradient(#5446a0,#2c2168)", "#ffe2a0", "#2a2156", "#fff", "#1f1850", "#f8ce66", "", false),
    // Aippasi
    Look("linear-gradient(#0d1833,#1c2748)", "#fff", "linear-gradient(#b0191e,#780c14)", "#ffe6c8", "#ffd36e", "none", "#ffd36e", "#5e0f1b", "#ffe6c8", "#ffd36e", "#7d1c28", "linear-gradient(#a8202a,#650d18)", "#ffe2a0", "#1b2137", "#fff", "#0d1833", "#ffd36e", "", false),
    // Karthigai
    Look("linear-gradient(#3a100c,#5c1c10)", "#ffe2ae", "linear-gradient(#9a2516,#5e110c)", "#ffe0be", "#ffd07a", "none", "#ffd07a", "#561a13", "#ffe0be", "#ffd07a", "#74281b", "linear-gradient(#ab3d24,#6c1c11)", "#ffe0a0", "#3d1a12", "#ffe9cc", "#3a100c", "#ffd07a", "", false),
    // Margazhi
    Look("linear-gradient(#5f7389,#93a5b7)", "#fff", "linear-gradient(#fbfcfe,#e3e9f1)", "#26303c", "#b3301c", "none", "#b3301c", "#f7f9fc", "#26303c", "#7a1c12", "#e6ecf4", "linear-gradient(#fdf8ee,#e6d9c2)", "#a02a1a", "#47525c", "#fff", "#fbf3e2", "#7a1c12", "", false),
    // Thai
    Look("linear-gradient(#3a90d0,#94cdee)", "#08243a", "linear-gradient(#ffe07a,#f6ba2e)", "#4a2410", "#96201a", "linear-gradient(#c9372a 20%,#fffaf0 20%)", "#a3231a", "#fff6dc", "#4a2410", "#96201a", "#fdeab8", "linear-gradient(#ffd45e,#ee9f26)", "#8a2212", "#6a5a2c", "#fff", "#8a3416", "#ffe08a", "", false),
    // Maasi
    Look("linear-gradient(#0b2138,#164364)", "#fff", "linear-gradient(#1a5480,#0f3453)", "#dcecf8", "#f8d06c", "none", "#f8d06c", "#123a5a", "#dcecf8", "#f8d06c", "#1f5a86", "linear-gradient(#2a6d9c,#123f62)", "#ffe2a0", "#15304a", "#fff", "#0b2138", "#f8d06c", "", false),
    // Panguni
    Look("linear-gradient(#fcf5e6,#f6e6c8)", "#2e1a1e", "linear-gradient(#fffbf3,#fdf0e0)", "#40222c", "#ad1d69", "none", "#ad1d69", "#fffaf0", "#40222c", "#ad1d69", "#fdeadb", "linear-gradient(#d24a90,#96195a)", "#fff0dc", "#6f5b3c", "#fff", "#96195a", "#ffe2b4", "linear-gradient(#e272a8,#b32a72)", true),
)
