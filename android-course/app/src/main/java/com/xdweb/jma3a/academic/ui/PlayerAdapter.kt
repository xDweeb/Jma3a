package com.xdweb.jma3a.academic.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.databinding.RowPlayerBinding

class PlayerAdapter(private val onRemove: (String) -> Unit) :
    ListAdapter<String, PlayerAdapter.Holder>(Names) {

    class Holder(val row: RowPlayerBinding) : RecyclerView.ViewHolder(row.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(RowPlayerBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val name = getItem(position)
        with(holder.row) {
            this.name.text = name
            remove.contentDescription = root.context.getString(R.string.remove_named, name)
            remove.setOnClickListener { onRemove(name) }
        }
    }

    private object Names : DiffUtil.ItemCallback<String>() {
        override fun areItemsTheSame(oldItem: String, newItem: String) = oldItem == newItem
        override fun areContentsTheSame(oldItem: String, newItem: String) = oldItem == newItem
    }
}
