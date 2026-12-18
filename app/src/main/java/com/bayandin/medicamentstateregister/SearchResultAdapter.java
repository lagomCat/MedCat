package com.bayandin.medicamentstateregister;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class SearchResultAdapter extends RecyclerView.Adapter<SearchResultAdapter.SearchResultViewHolder> {

    private List<SearchResultItem> searchResultItems = new ArrayList<>();
    private OnSearchResultClickListener onSearchResultClickListener;

    void setOnSearchResultClickListener(OnSearchResultClickListener onSearchResultClickListener) {
        this.onSearchResultClickListener = onSearchResultClickListener;
    }

    @SuppressLint("NotifyDataSetChanged")
    public void setSearchResults(List<SearchResultItem> searchResultItems) {
        this.searchResultItems = searchResultItems != null ? searchResultItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public SearchResultViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(
                R.layout.activity_search_result_item,
                parent,
                false
        );
        return new SearchResultViewHolder(view);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(SearchResultViewHolder viewHolder, int position) {
        SearchResultItem item = searchResultItems.get(position);
        viewHolder.textResultTitle.setText(item.getTitle());
        viewHolder.textResultSubtitle.setText(item.getSubtitle());
        viewHolder.textResultPrice.setText(item.getPrice());
        viewHolder.textResultPackaging.setText(item.getPackaging());
        viewHolder.textResultBarcode.setText(item.getBarcode());

        viewHolder.itemView.setOnClickListener(v -> {
            if (onSearchResultClickListener != null) {
                onSearchResultClickListener.onSearchResultClick(item);
            }
        });

        viewHolder.itemView.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                hideKeyboard(v);
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return searchResultItems.size();
    }

    public static class SearchResultViewHolder extends RecyclerView.ViewHolder {

        private final TextView textResultTitle;
        private final TextView textResultSubtitle;
        private final TextView textResultPrice;
        private final TextView textResultPackaging;
        private final TextView textResultBarcode;

        public SearchResultViewHolder(@NonNull View itemView) {
            super(itemView);
            textResultTitle = itemView.findViewById(R.id.textResultTitle);
            textResultSubtitle = itemView.findViewById(R.id.textResultSubtitle);
            textResultPrice = itemView.findViewById(R.id.textResultPrice);
            textResultPackaging = itemView.findViewById(R.id.textResultPackaging);
            textResultBarcode = itemView.findViewById(R.id.textResultBarcode);
        }
    }

    interface OnSearchResultClickListener {
        void onSearchResultClick(SearchResultItem searchResultItem);
    }

    public void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) view.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }
}
