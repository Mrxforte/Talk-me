package uz.talkme.next.presentation

import uz.talkme.next.domain.TutorCatalog

/** One lightweight, JS-free 21-card gallery instead of 21 WebViews. */
object TutorGalleryHtml {
    private fun escape(value: String): String = value
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&#39;")

    fun build(selectedName: String): String {
        val cards = TutorCatalog.items.joinToString("\n") { avatar ->
            val state = if (avatar.name == selectedName) " selected" else ""
            val caption = if (avatar.isOriginal) "Original AI Robot" else avatar.role
            """<a class="card__STATE__" href="talkme://tutor/__ID__"
                   style="--accent:__ACCENT__">
                   <div class="portrait"><img src="__ID__.svg" loading="lazy" decoding="async" alt="__NAME__ full body"/></div>
                   <strong>__NAME__</strong><span>__CAPTION__</span>
                </a>"""
                .replace("__STATE__", state)
                .replace("__ID__", avatar.id)
                .replace("__ACCENT__", avatar.accent)
                .replace("__NAME__", escape(avatar.name))
                .replace("__CAPTION__", escape(caption))
        }
        return """
<!DOCTYPE html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
<style>
*{box-sizing:border-box}html,body{margin:0;min-height:100%;background:#0B141D;color:#E8FFF6;
font-family:system-ui,-apple-system,Roboto,sans-serif}
.grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;padding:10px 4px 30px}
.card{display:flex;flex-direction:column;border:1px solid #31515A;border-radius:21px;
overflow:hidden;background:linear-gradient(170deg,#1B3143,#101F2B);text-decoration:none;color:#fff;
box-shadow:0 8px 20px #061013bb;padding-bottom:13px}
.card.selected{border:2px solid #5EFFD0;box-shadow:0 0 0 1px #5EFFD080,0 0 18px #5EFFD020}
.portrait{height:188px;position:relative;overflow:hidden;background:#122637}
.portrait:after{content:"";position:absolute;bottom:0;left:0;right:0;height:30px;
background:linear-gradient(transparent,#142737);pointer-events:none}
.portrait img{width:100%;height:100%;object-fit:cover;object-position:center 50%}
strong{padding:10px 12px 3px;font-size:15px;line-height:1.15}
span{padding:0 12px;color:#B7CCD0;font-size:11px;min-height:28px;line-height:1.25}
</style></head><body><div class="grid">$cards</div></body></html>
""".trimIndent()
    }
}
