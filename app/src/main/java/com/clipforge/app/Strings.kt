package com.clipforge.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

val LocalLang = compositionLocalOf { "ar" }

object S {
    private val map = mapOf(
        "app_tagline" to ("مونتاج فيديو سريع وسهل" to "Fast and easy video editing"),
        "new_project" to ("مشروع جديد" to "New project"),
        "my_projects" to ("مشاريعي" to "My projects"),
        "no_projects" to ("ما عندك مشاريع بعد. اضغط مشروع جديد للبدء." to "No projects yet. Tap New project to start."),
        "delete" to ("حذف" to "Delete"),
        "delete_project_q" to ("تحذف هذا المشروع؟" to "Delete this project?"),
        "cancel" to ("إلغاء" to "Cancel"),
        "ok" to ("تم" to "OK"),
        "untitled" to ("مشروع بدون اسم" to "Untitled"),
        "rename" to ("تغيير الاسم" to "Rename"),
        "export" to ("تصدير" to "Export"),
        "language" to ("English" to "عربي"),
        "add_media" to ("إضافة" to "Add"),
        "text" to ("نص" to "Text"),
        "stickers" to ("ملصقات" to "Stickers"),
        "music" to ("موسيقى" to "Music"),
        "ratio" to ("المقاس" to "Ratio"),
        "filters" to ("فلاتر" to "Filters"),
        "adjust" to ("ألوان" to "Adjust"),
        "split" to ("تقسيم" to "Split"),
        "speed" to ("السرعة" to "Speed"),
        "volume" to ("الصوت" to "Volume"),
        "transition" to ("انتقال" to "Transition"),
        "fill" to ("الإطار" to "Frame"),
        "move_back" to ("للخلف" to "Earlier"),
        "move_fwd" to ("للأمام" to "Later"),
        "duplicate" to ("تكرار" to "Duplicate"),
        "edit" to ("تعديل" to "Edit"),
        "style" to ("الشكل" to "Style"),
        "animation" to ("الحركة" to "Animation"),
        "duration" to ("المدة" to "Duration"),
        "replace" to ("استبدال" to "Replace"),
        "empty_timeline" to ("اضغط + لإضافة فيديو أو صور" to "Tap + to add video or photos"),
        "add_music" to ("+ إضافة موسيقى" to "+ Add music"),
        "brightness" to ("السطوع" to "Brightness"),
        "contrast" to ("التباين" to "Contrast"),
        "saturation" to ("التشبع" to "Saturation"),
        "fade_in" to ("ظهور تدريجي" to "Fade in"),
        "fade_out" to ("اختفاء تدريجي" to "Fade out"),
        "fit" to ("ملاءمة" to "Fit"),
        "fill_crop" to ("ملء الشاشة" to "Fill"),
        "trans_len" to ("مدة الانتقال" to "Length"),
        "apply_all" to ("تطبيق على الكل" to "Apply to all"),
        "anim_in" to ("دخول" to "In"),
        "anim_out" to ("خروج" to "Out"),
        "anim_len" to ("مدة الحركة" to "Animation length"),
        "type_text" to ("اكتب النص" to "Type your text"),
        "default_text" to ("اكتب نصك هنا" to "Your text here"),
        "size" to ("الحجم" to "Size"),
        "bold" to ("عريض" to "Bold"),
        "outline" to ("حدود" to "Outline"),
        "box" to ("خلفية" to "Background"),
        "color" to ("اللون" to "Color"),
        "quality" to ("الجودة" to "Quality"),
        "exporting" to ("جاري التصدير…" to "Exporting…"),
        "export_done" to ("تم الحفظ في المعرض (Movies/ClipForge)" to "Saved to gallery (Movies/ClipForge)"),
        "export_failed" to ("فشل التصدير" to "Export failed"),
        "share" to ("مشاركة" to "Share"),
        "close" to ("إغلاق" to "Close"),
        "need_clips" to ("أضف مقطعاً واحداً على الأقل" to "Add at least one clip"),
        "first_clip_no_trans" to ("الانتقال يكون بين مقطعين، اختر المقطع الثاني أو بعده" to "Transitions go between clips — pick the 2nd clip or later"),
        "preview_safe" to ("المعاينة بدون تأثير السرعة على هذا الجهاز، والتصدير راح يكون صحيح" to "Preview ignores speed on this device; the export will be correct"),
        "missing_file" to ("بعض الملفات ما انلقت أو انحذفت" to "Some files are missing"),
        "trim_hint" to ("اسحب الحواف البيضاء للقص" to "Drag the white edges to trim"),
        "mute" to ("كتم" to "Mute"),
    )

    fun get(key: String, lang: String): String {
        val p = map[key] ?: return key
        return if (lang == "en") p.second else p.first
    }
}

@Composable
fun t(key: String): String = S.get(key, LocalLang.current)

/** Label tables: value -> (ar, en). */
object Labels {
    val filters = linkedMapOf(
        "none" to ("بدون" to "None"), "bw" to ("أبيض وأسود" to "B&W"), "warm" to ("دافئ" to "Warm"),
        "cool" to ("بارد" to "Cool"), "vivid" to ("حيوي" to "Vivid"), "vintage" to ("قديم" to "Vintage"),
        "sepia" to ("بني" to "Sepia"), "film" to ("سينمائي" to "Cinematic"), "fade" to ("باهت" to "Faded"),
        "negative" to ("سالب" to "Negative"),
    )
    val transitions = linkedMapOf(
        "none" to ("بدون" to "None"), "fade_black" to ("عبر الأسود" to "Through black"),
        "fade_white" to ("وميض أبيض" to "Flash white"), "zoom_in" to ("تقريب" to "Zoom in"),
        "zoom_out" to ("تبعيد" to "Zoom out"), "slide_left" to ("انزلاق يسار" to "Slide left"),
        "slide_right" to ("انزلاق يمين" to "Slide right"), "slide_up" to ("انزلاق أعلى" to "Slide up"),
    )
    val anims = linkedMapOf(
        "none" to ("بدون" to "None"), "fade" to ("تلاشي" to "Fade"), "slide_up" to ("من الأسفل" to "From bottom"),
        "slide_down" to ("من الأعلى" to "From top"), "slide_left" to ("من اليمين" to "From right"),
        "slide_right" to ("من اليسار" to "From left"), "pop" to ("قفزة" to "Pop"),
    )
    val presets = linkedMapOf(
        "title" to ("عنوان" to "Title"), "subtitle" to ("ترجمة" to "Subtitle"), "neon" to ("نيون" to "Neon"),
        "yellow" to ("أصفر" to "Yellow"), "boxed" to ("صندوق" to "Boxed"), "red" to ("تنبيه" to "Alert"),
    )
    val aspects = linkedMapOf(
        "9:16" to ("9:16 تيك توك" to "9:16 TikTok"), "16:9" to ("16:9 يوتيوب" to "16:9 YouTube"),
        "1:1" to ("1:1 مربع" to "1:1 Square"), "4:5" to ("4:5 انستغرام" to "4:5 Instagram"),
    )

    fun of(table: Map<String, Pair<String, String>>, key: String, lang: String): String {
        val p = table[key] ?: return key
        return if (lang == "en") p.second else p.first
    }
}

val STICKERS = ("😀 😂 🥹 😍 😎 🤩 😭 😡 🤯 🥳 😴 🤔 👍 👎 👏 🙏 💪 👀 ❤️ 💔 🔥 ✨ ⭐ 🌟 💯 ✅ ❌ ⚡ " +
        "🎉 🎁 🎵 🎬 📸 🎮 ⚽ 🏆 🚀 💰 💡 📌 📍 ⏰ ☀️ 🌙 🌈 ☁️ 🌹 🌸 🍕 ☕ 🐱 🐶 👑 💎 " +
        "➡️ ⬅️ ⬆️ ⬇️ ❓ ❗ 💬 🇮🇶 🕌 🤲 🌴").split(" ").filter { it.isNotBlank() }
