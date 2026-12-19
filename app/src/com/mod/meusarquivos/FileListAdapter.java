package com.mod.meusarquivos;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class FileListAdapter extends BaseAdapter {

    private final Context context;
    private final List<File> files = new ArrayList<File>();

    public FileListAdapter(Context context) {
        this.context = context;
    }

    public void setFiles(List<File> newFiles) {
        files.clear();
        if (newFiles != null) {
            files.addAll(newFiles);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return files.size();
    }

    @Override
    public File getItem(int position) {
        return files.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static class Holder {
        TextView icon;
        TextView name;
        TextView details;
        TextView arrow;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Holder holder;
        if (convertView == null) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(8), dp(12), dp(8));
            row.setMinimumHeight(dp(66));
            row.setBackgroundColor(ThemeUtils.get(context, ThemeUtils.COLOR_SURFACE));

            holder = new Holder();
            holder.icon = new TextView(context);
            holder.icon.setGravity(Gravity.CENTER);
            holder.icon.setTextColor(Color.WHITE);
            holder.icon.setTextSize(11);
            holder.icon.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(holder.icon, new LinearLayout.LayoutParams(dp(46), dp(46)));

            LinearLayout texts = new LinearLayout(context);
            texts.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams textsLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            textsLp.leftMargin = dp(14);
            textsLp.rightMargin = dp(8);
            row.addView(texts, textsLp);

            holder.name = new TextView(context);
            holder.name.setTextColor(ThemeUtils.get(context, ThemeUtils.COLOR_TEXT_DARK));
            holder.name.setTextSize(16);
            holder.name.setMaxLines(2);
            holder.name.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(holder.name, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            holder.details = new TextView(context);
            holder.details.setTextColor(ThemeUtils.get(context, ThemeUtils.COLOR_TEXT_GRAY));
            holder.details.setTextSize(12);
            holder.details.setSingleLine(true);
            holder.details.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams detailsLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            detailsLp.topMargin = dp(2);
            texts.addView(holder.details, detailsLp);

            holder.arrow = new TextView(context);
            holder.arrow.setText("›");
            holder.arrow.setTextColor(ThemeUtils.get(context, ThemeUtils.COLOR_TEXT_GRAY));
            holder.arrow.setTextSize(26);
            row.addView(holder.arrow);

            convertView = row;
            convertView.setTag(holder);
        } else {
            holder = (Holder) convertView.getTag();
        }

        File file = getItem(position);
        holder.icon.setText(FileUtils.iconLabel(file));
        GradientDrawable iconBg = new GradientDrawable();
        iconBg.setColor(FileUtils.iconColor(file));
        iconBg.setCornerRadius(dp(12));
        holder.icon.setBackground(iconBg);
        holder.name.setText(file.getName());
        if (file.isDirectory()) {
            holder.details.setText("Pasta");
            holder.arrow.setVisibility(View.VISIBLE);
        } else {
            holder.details.setText(FileUtils.formatSize(file.length())
                    + "  •  " + FileUtils.formatDate(file.lastModified()));
            holder.arrow.setVisibility(View.GONE);
        }
        return convertView;
    }
}
