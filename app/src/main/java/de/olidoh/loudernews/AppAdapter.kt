package de.olidoh.loudernews

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.slider.Slider

data class AppEntry(val pkg: String, val label: String, val icon: Drawable?)

class AppAdapter(private val prefs: Prefs) : RecyclerView.Adapter<AppAdapter.Holder>() {
    private var items: List<AppEntry> = emptyList()

    fun submit(list: List<AppEntry>) {
        items = list
        notifyDataSetChanged()
    }

    class Holder(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.icon)
        val name: TextView = v.findViewById(R.id.name)
        val value: TextView = v.findViewById(R.id.value)
        val slider: Slider = v.findViewById(R.id.slider)
        val clarity: com.google.android.material.materialswitch.MaterialSwitch = v.findViewById(R.id.clarity)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: Holder, position: Int) {
        val app = items[position]
        h.icon.setImageDrawable(app.icon)
        h.name.text = app.label
        val gain = prefs.appGain(app.pkg)

        h.slider.clearOnChangeListeners()
        h.slider.value = if (gain < 0) -0.5f else gain / 10f
        h.slider.setLabelFormatter { v -> label(toGain(v)) }
        h.value.text = label(gain)
        h.clarity.setOnCheckedChangeListener(null)
        h.clarity.isChecked = prefs.effectiveClarity(app.pkg)
        h.clarity.setOnCheckedChangeListener { _, on -> prefs.setAppClarity(app.pkg, on) }
        h.slider.addOnChangeListener { _, v, fromUser ->
            if (fromUser) {
                val g = toGain(v)
                prefs.setAppGain(app.pkg, g)
                h.value.text = label(g)
            }
        }
    }

    private fun toGain(v: Float): Int = if (v < 0f) -1 else Math.round(v * 10)

    private fun label(gain: Int) = if (gain < 0) "Standard" else Prefs.format(gain)
}
