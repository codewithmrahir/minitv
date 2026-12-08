package com.mtv.minitv

import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy

class ChannelAdapter(
    private val channelList: List<Channel>,
    private val favoriteKeyProvider: (Channel) -> String,
    private val onChannelClick: (Int, Channel) -> Unit,
    private val onChannelLongClick: (Int, Channel) -> Unit
) : RecyclerView.Adapter<ChannelAdapter.ChannelViewHolder>() {

    private var selectedPosition = -1
    private var channelsLocked = true
    private var favoriteKeys: Set<String> = emptySet()

    class ChannelViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivLogo: ImageView = view.findViewById(R.id.ivChannelLogo)
        val tvName: TextView = view.findViewById(R.id.tvChannelName)
        val ivFavoriteBadge: ImageView = view.findViewById(R.id.ivFavoriteBadge)
        val ivLockBadge: ImageView = view.findViewById(R.id.ivLockBadge)
        val rootLayout: ViewGroup = view.findViewById(R.id.cardChannel)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChannelViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_channel, parent, false)
        return ChannelViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChannelViewHolder, position: Int) {
        val channel = channelList[position]
        holder.tvName.text = channel.name

        // Active selection highlight
        holder.rootLayout.isActivated = (position == selectedPosition)

        // Favorite heart badge
        val isFav = favoriteKeys.contains(favoriteKeyProvider(channel))
        holder.ivFavoriteBadge.visibility = if (isFav) View.VISIBLE else View.GONE

        // Lock badge & subtle dim when access is locked
        holder.ivLockBadge.visibility = if (channelsLocked) View.VISIBLE else View.GONE
        holder.ivLogo.alpha = if (channelsLocked) 0.58f else 1.0f

        // --- Hybrid Loading Logic (Offline + Online) ---
        if (channel.logoResId != 0) {
            holder.ivLogo.setImageResource(channel.logoResId)
        } else {
            val logoUrl = channel.logoUrl.ifEmpty { channel.logo }
            if (logoUrl.isNotEmpty()) {
                Glide.with(holder.itemView.context)
                    .load(logoUrl)
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_report_image)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .dontAnimate()
                    .into(holder.ivLogo)
            } else {
                holder.ivLogo.setImageResource(android.R.drawable.ic_menu_gallery)
            }
        }

        // TV Remote Focus Zoom
        holder.itemView.setOnFocusChangeListener { view, hasFocus ->
            if (hasFocus) {
                view.animate().scaleX(1.08f).scaleY(1.08f).setDuration(150).start()
            } else {
                view.animate().scaleX(1.0f).scaleY(1.0f).setDuration(150).start()
            }
        }

        holder.itemView.setOnClickListener {
            val adapterPos = holder.bindingAdapterPosition
            if (adapterPos == RecyclerView.NO_POSITION) return@setOnClickListener
            if (!channelsLocked) {
                val previousSelected = selectedPosition
                selectedPosition = adapterPos
                if (previousSelected != -1 && previousSelected < itemCount) {
                    notifyItemChanged(previousSelected)
                }
                notifyItemChanged(selectedPosition)
            }

            onChannelClick(adapterPos, channel)
        }

        holder.itemView.isLongClickable = true
        holder.itemView.setOnLongClickListener { view ->
            val adapterPos = holder.bindingAdapterPosition
            if (adapterPos == RecyclerView.NO_POSITION) return@setOnLongClickListener false
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onChannelLongClick(adapterPos, channel)
            true
        }
    }

    override fun getItemCount(): Int = channelList.size

    fun setSelected(position: Int) {
        val previousSelected = selectedPosition
        selectedPosition = position
        if (previousSelected != -1 && previousSelected < itemCount) {
            notifyItemChanged(previousSelected)
        }
        if (selectedPosition != -1 && selectedPosition < itemCount) {
            notifyItemChanged(selectedPosition)
        }
    }

    fun setFavoriteKeys(keys: Set<String>) {
        favoriteKeys = HashSet(keys)
        notifyDataSetChanged()
    }

    fun setChannelsLocked(locked: Boolean) {
        if (channelsLocked == locked) return
        channelsLocked = locked
        if (locked) {
            selectedPosition = -1
        }
        notifyDataSetChanged()
    }
}