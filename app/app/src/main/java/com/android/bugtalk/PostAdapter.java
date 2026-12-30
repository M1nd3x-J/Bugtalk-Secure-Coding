package com.android.bugtalk;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.imageview.ShapeableImageView;

import java.util.ArrayList;
import java.util.List;

public class PostAdapter extends RecyclerView.Adapter<PostAdapter.ViewHolder> {
    private final List<Post> posts = new ArrayList<>();

    public interface OnPostClickListener {
        void onPostClick(Post post);
    }

    private final OnPostClickListener listener;

    public PostAdapter(OnPostClickListener listener) {
        this.listener = listener;
    }

    public void setPosts(List<Post> newPosts) {
        posts.clear();
        posts.addAll(newPosts);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_post, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Post post = posts.get(position);
        Context context = holder.itemView.getContext();

        holder.postTitle.setText(post.title);
        // 앞: 비밀글이면 자물쇠, 뒤: 이미지 첨부면 이미지 아이콘 (0 = 그림 없음)
        holder.postTitle.setCompoundDrawablesRelativeWithIntrinsicBounds(
                post.secret ? R.drawable.ic_lock : 0,
                0,
                post.hasImage ? R.drawable.ic_image : 0,
                0);

        holder.postMeta.setText(context.getString(R.string.post_meta, post.author, TimeUtil.format(context, post.createdAt)));

        // 프로필 사진을 등록한 사람만 표시
        holder.authorImage.setVisibility(post.authorImage != null ? View.VISIBLE : View.GONE);
        ImageUtil.load(holder.authorImage, post.authorImage);   // 재사용된 줄이면 이전 사진 지우기

        holder.commentCount.setText(String.valueOf(post.commentCount));
        holder.viewCount.setText(String.valueOf(post.viewCount));

        holder.itemView.setOnClickListener(v -> listener.onPostClick(post));
    }

    @Override
    public int getItemCount() {
        return posts.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView postTitle;
        final TextView postMeta;
        final ShapeableImageView authorImage;
        final TextView commentCount;
        final TextView viewCount;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            postTitle = itemView.findViewById(R.id.post_title);
            postMeta = itemView.findViewById(R.id.post_meta);
            authorImage = itemView.findViewById(R.id.author_image);
            commentCount = itemView.findViewById(R.id.comment_count);
            viewCount = itemView.findViewById(R.id.view_count);
        }
    }
}