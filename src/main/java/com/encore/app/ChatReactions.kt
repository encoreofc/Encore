package com.encore.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// The five reaction icons of the design (Components > Icons > "24 / Reaction / ..."), drawn from the design's own
// vector paths on the 24 x 24 grid. tx/ty is where the vector sits inside the 24 grid; Thumbs down is Thumbs up
// flipped upside down (the design stores it as a flip), so it is drawn with flip = true.
internal enum class ReactKind(val path: String, val tx: Float, val ty: Float, val flip: Boolean) {
    Love("M10.0001 16.9998C10.9077 17.0335 17.2333 12.9488 19.1353 8.85454C20.2893 6.37012 20.2882 4.06058 19.132 2.3507C18.1364 0.878608 16.3962 3.15238e-14 14.4777 3.17871e-14C11.7118 3.21665e-14 10.575 2.68418 10.0001 2.68418C9.42509 2.68418 8.42213 3.23663e-14 5.52265 3.21665e-14C3.6035 3.19668e-14 1.86348 0.878822 0.867904 2.3507C-0.288337 4.06036 -0.289226 6.37012 0.864793 8.85475C2.76705 12.9484 9.09241 16.9661 10.0001 16.9998Z", 2.0f, 4.0f, false),
    Up("M0 13.3185C0 12.0769 0.0872402 10.2867 0.393569 9.78921C0.699899 9.2917 3.37046 6.82769 4.23394 4.8211C5.09743 2.81451 5.24635 -2.64843e-08 6.66448 0C8.08261 2.64843e-08 8.54711 1.07299 8.39665 3.27715C8.24619 5.48132 7.19249 6.8417 7.93351 7.37855C8.43701 7.74333 9.32516 7.14674 11.4795 7.14674C12.418 7.14674 14 7.14674 14 8.40487C14 9.66301 13.7229 9.51859 13.5964 10.3727C13.47 11.2267 13.8508 11.6408 13.4302 12.6044C13.0095 13.568 12.4917 13.6862 12.2509 14.3763C12.0102 15.0664 12.0945 15.8083 10.9684 16.8194C9.8422 17.8305 8.04477 18 6.66448 18C5.28419 18 1.18342 17.5376 0.618626 16.2318C0.0538331 14.9261 0 14.4502 0 13.3185Z", 5.0f, 3.0f, false),
    Down("M0 13.3185C0 12.0769 0.0872402 10.2867 0.393569 9.78921C0.699899 9.2917 3.37046 6.82769 4.23394 4.8211C5.09743 2.81451 5.24635 -2.64843e-08 6.66448 0C8.08261 2.64843e-08 8.54711 1.07299 8.39665 3.27715C8.24619 5.48132 7.19249 6.8417 7.93351 7.37855C8.43701 7.74333 9.32516 7.14674 11.4795 7.14674C12.418 7.14674 14 7.14674 14 8.40487C14 9.66301 13.7229 9.51859 13.5964 10.3727C13.47 11.2267 13.8508 11.6408 13.4302 12.6044C13.0095 13.568 12.4917 13.6862 12.2509 14.3763C12.0102 15.0664 12.0945 15.8083 10.9684 16.8194C9.8422 17.8305 8.04477 18 6.66448 18C5.28419 18 1.18342 17.5376 0.618626 16.2318C0.0538331 14.9261 0 14.4502 0 13.3185Z", 5.0f, 21.0f, true),
    Lol("M16.2765 13.0303L17.0565 12.6777C17.4797 12.4736 17.9439 12.2382 18.4493 11.9714L18.9726 11.7156C19.4886 11.444 19.7054 10.937 19.6231 10.1946C19.6002 9.98756 19.5244 9.75666 19.3958 9.50156C19.2673 9.24656 19.0637 9.16926 18.7851 9.26966L15.9437 10.6309C15.9402 10.1978 15.9434 9.72346 15.9531 9.20786C16.0179 4.56446 15.9882 1.68296 15.8641 0.563162C15.833 0.283162 15.7922 0.116362 15.7417 0.0624616C15.5596 -0.0724384 15.1342 0.0111616 14.4656 0.313362C13.7864 0.620462 13.4238 0.918562 13.3779 1.20776C13.3539 3.40416 13.3366 5.61046 13.3259 7.82646C13.3172 11.1663 13.3419 13.0979 13.3999 13.6213C13.4498 14.0716 14.4087 13.8746 16.2765 13.0303ZM9.18265 16.2945C7.92365 16.7997 7.07525 16.6112 6.63755 15.7291C6.19985 14.8469 5.91895 13.846 5.79485 12.7262C5.73815 12.215 5.70395 11.6553 5.69225 11.0471C5.63715 9.14202 5.84325 7.43202 6.31055 5.91712C6.77785 4.40212 7.63755 3.36162 8.88985 2.79552L8.92175 2.78112C10.1835 2.30022 11.0349 2.49052 11.4757 3.35202C11.9167 4.21352 12.1974 5.18592 12.3174 6.26922C12.3767 6.80472 12.4076 7.38512 12.4101 8.01032C12.5375 12.4773 11.4616 15.2387 9.18265 16.2945ZM9.10625 13.6449C9.71645 13.318 9.99115 11.775 9.93055 9.01612C9.91995 8.31792 9.88365 7.68892 9.82165 7.12902C9.78515 6.80042 9.71575 6.37482 9.61325 5.85242C9.51075 5.32992 9.28565 5.10902 8.93795 5.18952C8.59835 5.34302 8.36665 5.86632 8.24275 6.75952C8.11885 7.65272 8.06855 8.65642 8.09175 9.77072C8.10365 10.481 8.14055 11.1162 8.20265 11.6761C8.24045 12.0169 8.31355 12.4503 8.42205 12.9765C8.53055 13.5026 8.75855 13.7254 9.10625 13.6449ZM3.73237 18.7008L2.95237 19.0534C1.08447 19.8978 0.12567 20.0948 0.0756703 19.6444C0.0176703 19.1211 -0.00692965 17.1894 0.00167035 13.8496C0.0123703 11.6336 0.0296704 9.42742 0.0536704 7.23092C0.0996704 6.94172 0.46227 6.64362 1.14147 6.33662C1.81007 6.03432 2.23537 5.95072 2.41747 6.08572C2.46807 6.13952 2.50887 6.30642 2.53987 6.58632C2.66397 7.70612 2.69367 10.5877 2.62887 15.231C2.61917 15.7466 2.61607 16.221 2.61947 16.654L5.46087 15.2928C5.73947 15.1925 5.94307 15.2698 6.07167 15.5248C6.20027 15.7798 6.27597 16.0108 6.29897 16.2177C6.38127 16.9601 6.16437 17.4672 5.64847 17.7388L5.12517 17.9945C4.61977 18.2613 4.15547 18.4967 3.73237 18.7008Z", 2.9443297386169434f, 2.4671382904052734f, false),
    Wut("M14.1245 13.8091C14.2779 13.7951 14.4082 13.7392 14.5156 13.6414C14.6229 13.5437 14.6766 13.4179 14.6766 13.2643C14.7533 12.4261 14.9373 11.1444 15.2287 9.41909C15.5201 7.69383 15.8345 6.01397 16.1719 4.37951C16.5092 2.74505 16.7776 1.63446 16.977 1.04773C16.9923 0.991851 17 0.935972 17 0.880093C17 0.754366 16.9463 0.628638 16.839 0.50291C16.5322 0.195576 16.2524 0.0349243 15.9993 0.0209546C15.7463 0.00698487 15.5814 0 15.5047 0C15.1673 0 14.8376 0.0419092 14.5156 0.125728C14.1168 0.237485 13.8024 0.349243 13.5724 0.461001C13.3577 0.54482 13.235 0.691502 13.2043 0.901048C13.097 1.59953 12.9091 2.85681 12.6407 4.67288C12.3723 6.48894 12.1615 8.078 12.0081 9.44005C11.8548 10.8021 11.7781 11.7555 11.7781 12.3003C11.7781 12.6636 11.8011 12.922 11.8471 13.0757C12.0311 13.369 12.3455 13.5646 12.7903 13.6624C13.235 13.7602 13.6031 13.8091 13.8945 13.8091L14.1245 13.8091ZM5.16441 13.369C5.01872 13.5367 4.83852 13.6275 4.62382 13.6414C4.3171 13.6414 4.00654 13.603 3.69215 13.5262C3.37776 13.4494 3.1899 13.2922 3.12855 13.0547C3.08254 12.8452 3.05954 12.5448 3.05954 12.1537C3.05954 11.9721 3.07104 11.6473 3.09405 11.1793C3.11705 10.7113 3.20523 10.135 3.35859 9.45052C3.51195 8.76601 3.74966 8.27707 4.07172 7.9837C4.3171 7.8021 4.59314 7.60652 4.89986 7.39697C5.66667 6.922 6.34145 6.3702 6.92422 5.74156C7.30762 5.33644 7.49932 4.89639 7.49932 4.42142C7.49932 4.156 7.43798 3.88359 7.31529 3.60419C7.20794 3.33877 7.04691 3.15017 6.83221 3.03842C6.63284 2.92666 6.34145 2.87078 5.95805 2.87078L5.84303 2.87078C4.46279 2.94063 3.61931 3.34575 3.31258 4.08615C3.20523 4.35157 3.15156 4.60303 3.15156 4.84051C3.15156 5.30151 3.32792 5.73458 3.68065 6.1397C3.788 6.26543 3.84168 6.39115 3.84168 6.51688C3.84168 6.55879 3.82251 6.63911 3.78417 6.75786C3.74583 6.8766 3.62697 6.97788 3.4276 7.0617C3.05954 7.18743 2.69914 7.25029 2.34641 7.25029C1.90167 7.25029 1.41475 7.10361 0.885656 6.81024C0.356563 6.51688 0.0613442 5.86729 0 4.86147L0 4.77765C0 4.07916 0.203203 3.35972 0.609608 2.61932C1.01601 1.87893 1.69463 1.25728 2.64547 0.754366C3.50429 0.307334 4.61615 0.0838184 5.98106 0.0838184L6.34912 0.0838184C7.59134 0.125728 8.64569 0.520373 9.51218 1.26775C10.3787 2.01513 10.8656 2.94761 10.9729 4.06519L10.9729 4.19092C10.9729 5.05704 10.6662 5.7695 10.0528 6.32829C9.43933 6.88708 8.74921 7.36903 7.98241 7.77416C7.09292 8.23516 6.47948 8.7241 6.14208 9.24098C5.86604 9.77183 5.65133 10.3586 5.49797 11.0012C5.39062 11.4342 5.33694 11.8463 5.33694 12.2375C5.33694 12.4331 5.35228 12.6286 5.38295 12.8242L5.38295 12.8661C5.38295 13.0338 5.3101 13.2014 5.16441 13.369ZM5.60149 17.4657C5.21042 17.8219 4.7465 18 4.20974 18C3.65765 18 3.18606 17.8219 2.79499 17.4657C2.40392 17.1094 2.20839 16.6868 2.20839 16.1979C2.20839 15.695 2.40392 15.2654 2.79499 14.9092C3.18606 14.553 3.65765 14.3749 4.20974 14.3749C4.7465 14.3749 5.21042 14.553 5.60149 14.9092C5.99256 15.2654 6.18809 15.695 6.18809 16.1979C6.18809 16.6868 5.99256 17.1094 5.60149 17.4657ZM14.32 17.4657C13.929 17.8219 13.4574 18 12.9053 18C12.3685 18 11.9046 17.8219 11.5135 17.4657C11.1225 17.1094 10.9269 16.6868 10.9269 16.1979C10.9269 15.695 11.1225 15.2654 11.5135 14.9092C11.9046 14.553 12.3685 14.3749 12.9053 14.3749C13.4574 14.3749 13.929 14.553 14.32 14.9092C14.7111 15.2654 14.9066 15.695 14.9066 16.1979C14.9066 16.6868 14.7111 17.1094 14.32 17.4657Z", 4.0f, 3.0f, false),
}

// the emoji we store for a reaction -> the design's icon (null = no design icon, the emoji itself is shown)
internal fun reactKind(emoji: String): ReactKind? = when (emoji.replace("\uFE0F", "")) {
    "❤", "♥", "💙", "💜" -> ReactKind.Love
    "👍" -> ReactKind.Up
    "👎" -> ReactKind.Down
    "😂", "🤣" -> ReactKind.Lol
    "😮", "😲", "❓", "‼", "⁉" -> ReactKind.Wut
    else -> null
}

// the emoji each design icon is stored as (used by the long-press menu)
internal fun reactEmoji(k: ReactKind): String = when (k) {
    ReactKind.Love -> "❤️"
    ReactKind.Up -> "👍"
    ReactKind.Down -> "👎"
    ReactKind.Lol -> "😂"
    ReactKind.Wut -> "😮"
}

@Composable
internal fun ReactionIcon(kind: ReactKind, color: Color, size: Dp = 16.dp) {
    val path = remember(kind) {
        PathParser().parsePathString(kind.path).toPath().apply { fillType = PathFillType.EvenOdd }
    }
    Canvas(Modifier.size(size)) {
        val s = this.size.width / 24f
        withTransform({
            scale(s, s, Offset.Zero)
            translate(kind.tx, kind.ty)
            if (kind.flip) scale(1f, -1f, Offset.Zero)
        }) {
            drawPath(path, color)
        }
    }
}

// One reaction chip, like the design's "Reaction" component: a 24dp round chip (a pill, 24dp per icon, when there is
// more than one), icons 16dp with 8dp between, 4dp inside the edge, then two small dots running back to the message
// corner. Behind it the same shape again, 3dp bigger, in the chat background, so the chip is cut out of the bubble.
// Fill: the grey of "my" bubbles on the left side, the bar white on the right side; 1dp border in the border grey.
// Icon colour: blue for a reaction I gave, grey for somebody else's.
// `mineSide` = the message is on the right (my message). Placement: see offsetX / the Box in Bubble.kt.
internal fun chipWidth(n: Int): Dp = (24 * n).dp

// where the chip's left edge sits, from the message bubble's own left edge (right-side messages) or right edge (left side)
internal fun chipShift(n: Int, mineSide: Boolean): Dp {
    val w = 24 * n
    return if (mineSide) (if (n == 1) 4 - w else 20 - w).dp else (if (n == 1) w - 4 else w - 20).dp
}

@Composable
internal fun ReactionChip(
    items: List<Pair<String, Boolean>>, // emoji, given by me
    mineSide: Boolean,
    onTap: (String) -> Unit
) {
    val n = items.size
    val w = chipWidth(n)
    val one = n == 1
    val ring = Ui.bg
    val fill = if (mineSide) Ui.soft else ChatBorder
    val edge = ChatBorder
    // dot positions from the chip's left edge: (8x8 dot, 4x4 dot)
    val d8 = (if (mineSide) (if (one) 14 else 24 * n - 26) else (if (one) 2 else 18)).dp
    val d4 = (if (mineSide) (if (one) 20 else 24 * n - 20) else (if (one) 0 else 16)).dp
    Box(Modifier.size(w, 30.dp)) {
        // ring (cut-out) behind everything
        Box(Modifier.offset((-3).dp, (-3).dp).size(w + 6.dp, 30.dp).background(ring, RoundedCornerShape(15.dp)))
        Box(Modifier.offset(d8 - 3.dp, 15.dp).size(14.dp).background(ring, CircleShape))
        Box(Modifier.offset(d4 - 3.dp, 23.dp).size(10.dp).background(ring, CircleShape))
        // border, then fill: chip, 8dp dot, 4dp dot
        Box(Modifier.offset((-1).dp, (-1).dp).size(w + 2.dp, 26.dp).background(edge, RoundedCornerShape(13.dp)))
        Box(Modifier.offset(d8 - 1.dp, 17.dp).size(10.dp).background(edge, CircleShape))
        Box(Modifier.offset(d4 - 1.dp, 25.dp).size(6.dp).background(edge, CircleShape))
        Box(Modifier.size(w, 24.dp).background(fill, RoundedCornerShape(12.dp)))
        Box(Modifier.offset(d8, 18.dp).size(8.dp).background(fill, CircleShape))
        Box(Modifier.offset(d4, 26.dp).size(4.dp).background(fill, CircleShape))
        Row(
            modifier = Modifier.offset(4.dp, 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (emoji, mine) ->
                val kind = reactKind(emoji)
                Box(Modifier.size(16.dp).clickable { onTap(emoji) }, contentAlignment = Alignment.Center) {
                    if (kind != null) ReactionIcon(kind, if (mine) ChatBlue else Ui.muted)
                    else Text(emoji, fontSize = fs(12f))
                }
            }
        }
    }
}
