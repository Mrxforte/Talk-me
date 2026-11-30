package uz.talkme.next.presentation

import org.json.JSONObject
import uz.talkme.next.domain.TutorAvatar

/**
 * Shared room builder for every selectable tutor. Vector scenery is inserted behind
 * the existing full-body SVG on the Android device; no extra bitmaps are downloaded.
 */
object TutorRoomBuilder {
    fun category(id: String): String = when (id) {
        "doctor" -> "Medical Studio"
        "pilot", "traveler" -> "Travel Studio"
        "developer", "scientist" -> "Technology Lab"
        "chef" -> "Cooking Studio"
        "astronaut" -> "Space Station"
        "grandma", "grandpa", "professor" -> "Library"
        "businessmentor", "businessman" -> "Office"
        "artist" -> "Art Room"
        "music" -> "Music Studio"
        "coach" -> "Fitness Studio"
        "fox" -> "Creative Playroom"
        "talkme_robot" -> "TalkMe AI Studio"
        else -> "Learning Room"
    }

    private fun encode(text: String): String = text.replace("&", "&amp;")
        .replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    fun roomMarkup(avatar: TutorAvatar): String {
        val accent = avatar.accent
        val name = encode(category(avatar.id).uppercase())
        val prop = when (category(avatar.id)) {
            "Medical Studio" -> """<path d="M286 293 h50 m-25 -25 v50" stroke="$accent" stroke-width="8" fill="none"/>"""
            "Travel Studio" -> """<path d="M283 292 l18 -10 l14 7 l25 -9 l-17 20 l-13 16 l-10 -13Z" fill="$accent"/>"""
            "Technology Lab" -> """<path d="M287 281 l-12 12 l12 12 m40 -24 l12 12 l-12 12" stroke="$accent" stroke-width="6" fill="none"/>"""
            "Cooking Studio" -> """<path d="M287 297 h42 v22 q-21 13 -42 0Z" fill="$accent" opacity=".7"/><path d="M299 288 q-9 -16 1 -28 m13 28 q9 -14 0 -26" stroke="$accent" stroke-width="3" fill="none"/>"""
            "Space Station" -> """<circle cx="308" cy="307" r="29" stroke="$accent" stroke-width="4" fill="none"/><ellipse cx="308" cy="307" rx="45" ry="13" stroke="$accent" fill="none" stroke-width="3"/>"""
            "Music Studio" -> """<path d="M315 271 v35 q-21 -10 -21 9 q16 8 20 -6 v-26 l18 -9 v33" stroke="$accent" stroke-width="7" fill="none"/>"""
            "Fitness Studio" -> """<path d="M279 300 h57 m-50 -13 v26 m43 -26 v26" stroke="$accent" stroke-width="9"/>"""
            "Library" -> """<g fill="$accent"><rect x="279" y="284" width="13" height="55"/><rect x="298" y="275" width="12" height="64"/><rect x="317" y="295" width="13" height="44"/></g>"""
            "Office" -> """<path d="M275 326 l17 -22 l16 7 l24 -41" stroke="$accent" stroke-width="5" fill="none"/><circle cx="332" cy="270" r="6" fill="$accent"/>"""
            "Art Room" -> """<circle cx="307" cy="300" r="33" fill="$accent" opacity=".4"/><circle cx="299" cy="293" r="5" fill="#FFCB8B"/><circle cx="316" cy="282" r="5" fill="#FBEFFE"/><circle cx="325" cy="302" r="5" fill="#B9FFEE"/>"""
            "Creative Playroom" -> """<circle cx="307" cy="307" r="26" fill="$accent" opacity=".4"/><path d="M307 265 v-17 M268 307 h-17 M339 270 l12 -12" stroke="$accent" stroke-width="4"/>"""
            else -> """<path d="M287 297 h40 m-20 -20 v40" stroke="$accent" stroke-width="5" opacity=".6"/>"""
        }
        return """
<g id="roomInterior" pointer-events="none" opacity=".80">
  <path d="M0 12 Q180 -20 360 12 V518 Q180 564 0 518 Z" fill="#132D43"/>
  <path d="M-20 92 Q180 -5 380 92" stroke="$accent" stroke-width="11" opacity=".24" fill="none"/>
  <rect x="22" y="144" width="316" height="293" rx="38" stroke="$accent" stroke-width="3" opacity=".5" fill="#081D30"/>
  <rect x="48" y="169" width="265" height="227" rx="27" stroke="#7CACD5" stroke-width="3" opacity=".29" fill="#254562"/>
  <path d="M48 351 Q180 324 312 351" stroke="$accent" stroke-width="4" fill="none" opacity=".39"/>
  <g fill="#83B4CE" opacity=".23"><rect x="58" y="302" width="22" height="89"/><rect x="85" y="273" width="20" height="119"/><rect x="275" y="299" width="27" height="92"/></g>
  <path d="M0 575 Q180 510 360 575 V780 H0 Z" fill="#11283D" opacity=".7"/>
  <path d="M0 614 Q180 549 360 614 M0 696 Q180 622 360 696" stroke="$accent" stroke-width="3" opacity=".16" fill="none"/>
  <rect x="10" y="301" width="77" height="151" rx="12" fill="#294358" opacity=".67" stroke="$accent" stroke-width="2"/>
  <path d="M23 342 h50 M23 380 h50 M23 418 h50" stroke="$accent" stroke-width="3" opacity=".38"/>
  <path d="M48 434 Q27 407 40 388 Q59 393 53 410 Q66 390 76 404 Q76 427 48 434" fill="#6DC4A5" opacity=".65"/>
  <rect x="271" y="264" width="72" height="129" rx="13" fill="#0B2436" opacity=".8" stroke="$accent" stroke-width="2"/>
  $prop
  <rect x="87" y="111" width="186" height="35" rx="17" fill="#061C2B" stroke="$accent" stroke-width="2" opacity=".85"/>
  <text x="180" y="134" text-anchor="middle" font-family="sans-serif" font-size="12" font-weight="bold" letter-spacing="1.2" fill="#E8FFF6">$name</text>
</g>""".trimIndent()
    }

    fun decorate(avatar: TutorAvatar): String {
        val room = JSONObject.quote(roomMarkup(avatar))
        val mouthY = if (avatar.archetype == "FOX") "268" else "251"
        return """
(function(){
  var svg=document.documentElement;
  if (!svg || svg.localName !== 'svg' || document.getElementById('talkmeRoom')) return;
  var actor=document.getElementById('actor');
  if (!actor) return;
  var ns='http://www.w3.org/2000/svg';
  var room=document.createElementNS(ns,'g');
  room.id='talkmeRoom';
  room.innerHTML=$room;
  svg.insertBefore(room,actor);
  var mouth=document.createElementNS(ns,'ellipse');
  mouth.id='mouthSpeech';mouth.setAttribute('cx','180');
  mouth.setAttribute('cy','$mouthY');mouth.setAttribute('rx','12');
  mouth.setAttribute('ry','2');mouth.setAttribute('fill','#63253C');
  mouth.setAttribute('opacity','0');actor.appendChild(mouth);
  var css=document.createElementNS(ns,'style');
  css.textContent="@keyframes talkmeMouth{0%,100%{transform:scaleY(.45)}50%{transform:scaleY(1.6)}}" +
      "[data-phase='speaking'] #handRight{animation-duration:.73s!important;}" +
      "[data-phase='speaking'] #mouthSpeech{animation:talkmeMouth .25s ease-in-out infinite;transform-origin:180px $mouthY!important;}" +
      "[data-phase='listening'] #eyes{animation-duration:2.7s!important;}" +
      "[data-phase='transcribing'] #actor{animation-duration:1.55s!important;}" +
      "@media(prefers-reduced-motion:reduce){#actor,#handRight,#eyes,#mouthSpeech{animation:none!important;}}";
  svg.appendChild(css);
})()
""".trimIndent()
    }
}
