package uz.talkme.next.presentation

import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import uz.talkme.next.R

/** Reusable XML row renderer: a single implementation for every learning screen. */
internal class LearningOptionRenderer(
    private val inflater: LayoutInflater,
    private val container: LinearLayout
) {
    fun clear() = container.removeAllViews()

    /** Accessible locked row with an actual shake animation instead of navigating. */
    fun addLocked(title: String, description: String, onLocked: () -> Unit) {
        val item = inflater.inflate(R.layout.item_learning_option, container, false)
        item.findViewById<TextView>(R.id.optionTitle).text = "🔒  $title"
        item.findViewById<TextView>(R.id.optionDescription).text = description
        item.contentDescription = "Locked: $title"
        item.setOnClickListener {
            val moves = floatArrayOf(-12f, 12f, -8f, 8f, 0f)
            val scale = item.resources.displayMetrics.density
            fun animateMove(i: Int) {
                if (i == moves.size) { onLocked(); return }
                item.animate().translationX(moves[i] * scale).setDuration(55L)
                    .withEndAction { animateMove(i + 1) }.start()
            }
            item.animate().cancel()
            animateMove(0)
        }
        container.addView(item)
    }
    fun add(
        title: String,
        description: String = "",
        selected: Boolean = false,
        onClick: () -> Unit
    ) {
        val item = inflater.inflate(R.layout.item_learning_option, container, false)
        item.findViewById<TextView>(R.id.optionTitle).apply {
            text = (if (selected) "✓  " else "") + title
            setTextColor(ContextCompat.getColor(context,
                if (selected) R.color.accent else R.color.text_primary))
        }
        item.findViewById<TextView>(R.id.optionDescription).apply {
            text = description
            visibility = if (description.isBlank()) View.GONE else View.VISIBLE
        }
        item.setOnClickListener { onClick() }
        container.addView(item)
    }
}
