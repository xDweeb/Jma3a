package com.xdweb.jma3a.academic.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import android.content.res.ColorStateList
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.core.content.ContextCompat
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.databinding.RowPlayerBinding
import java.util.Locale

class PlayerAdapter(private val onRemove: (String) -> Unit) :
    ListAdapter<String, PlayerAdapter.Holder>(Names) {

    class Holder(val row: RowPlayerBinding) : RecyclerView.ViewHolder(row.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(RowPlayerBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val name = getItem(position)
        with(holder.row) {
            this.name.text = name
            avatarBadge.text = name.firstOrNull()?.toString()?.uppercase(Locale.getDefault()).orEmpty()
            val accent = when (position % 3) {
                0 -> R.color.primary
                1 -> R.color.tertiary
                else -> R.color.secondary
            }
            avatarBadge.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(root.context, accent),
            )
            avatarBadge.setTextColor(
                ContextCompat.getColor(
                    root.context,
                    if (accent == R.color.secondary) R.color.on_secondary else R.color.on_primary,
                ),
            )
            remove.contentDescription = root.context.getString(R.string.remove_named, name)
            remove.setOnClickListener { onRemove(name) }
        }
    }

    private object Names : DiffUtil.ItemCallback<String>() {
        override fun areItemsTheSame(oldItem: String, newItem: String) = oldItem == newItem
        override fun areContentsTheSame(oldItem: String, newItem: String) = oldItem == newItem
    }
}
