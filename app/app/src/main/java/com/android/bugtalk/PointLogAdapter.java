package com.android.bugtalk;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PointLogAdapter extends RecyclerView.Adapter<PointLogAdapter.ViewHolder> {

    private final List<PointLog> logs = new ArrayList<>();

    public void setLogs(List<PointLog> newLogs) {
        logs.clear();
        logs.addAll(newLogs);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_point_log, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PointLog log = logs.get(position);
        Context context = holder.itemView.getContext();
        String amount = String.format(Locale.KOREA, "%,d", log.amount);

        if (log.isSent()) {
            holder.logText.setText(context.getString(R.string.log_sent, log.toNickname));
            holder.logAmount.setText(context.getString(R.string.amount_minus, amount));
            holder.logAmount.setTextColor(ContextCompat.getColor(context, R.color.red));
        } else {
            holder.logText.setText(context.getString(R.string.log_received, log.fromNickname));
            holder.logAmount.setText(context.getString(R.string.amount_plus, amount));
            holder.logAmount.setTextColor(ContextCompat.getColor(context, R.color.blue));
        }
        holder.logTime.setText(TimeUtil.formatDateTime(log.createdAt));
    }

    @Override
    public int getItemCount() {
        return logs.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView logText;
        final TextView logTime;
        final TextView logAmount;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            logText = itemView.findViewById(R.id.log_text);
            logTime = itemView.findViewById(R.id.log_time);
            logAmount = itemView.findViewById(R.id.log_amount);
        }
    }
}