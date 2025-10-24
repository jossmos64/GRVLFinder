package be.kuleuven.gt.grvlfinder.offline_maps;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import be.kuleuven.gt.grvlfinder.R;

/**
 * Adapter for available regions - shows realistic estimates
 */
class RegionAdapter extends RecyclerView.Adapter<RegionAdapter.ViewHolder> {
    private List<OSMRegionProvider.Region> regions;
    private final OnRegionClickListener listener;

    interface OnRegionClickListener {
        void onRegionClick(OSMRegionProvider.Region region);
    }

    public RegionAdapter(List<OSMRegionProvider.Region> regions, OnRegionClickListener listener) {
        this.regions = regions;
        this.listener = listener;
    }

    public void updateRegions(List<OSMRegionProvider.Region> regions) {
        this.regions = regions;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_region_available, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        OSMRegionProvider.Region region = regions.get(position);
        holder.bind(region, listener);
    }

    @Override
    public int getItemCount() {
        return regions.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView nameText;
        TextView detailsText;
        Button downloadButton;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            nameText = itemView.findViewById(R.id.regionName);
            detailsText = itemView.findViewById(R.id.regionDetails);
            downloadButton = itemView.findViewById(R.id.downloadButton);
        }

        public void bind(OSMRegionProvider.Region region, OnRegionClickListener listener) {
            nameText.setText(region.getFullName());

            // Show total size (road data + map file)
            long totalMB = region.estimatedRoadMB + region.estimatedMapMB;
            String details = String.format("%s • ~%d MB total",
                    region.continent,
                    totalMB);

            detailsText.setText(details);
            downloadButton.setOnClickListener(v -> listener.onRegionClick(region));
        }
    }
}

/**
 * Adapter for downloaded regions - shows road count and map file status
 */
class DownloadedRegionAdapter extends RecyclerView.Adapter<DownloadedRegionAdapter.ViewHolder> {
    private List<OfflineMapsActivity.DownloadedRegion> regions;
    private final OnDeleteListener listener;

    interface OnDeleteListener {
        void onDelete(OSMRegionProvider.Region region);
    }

    public DownloadedRegionAdapter(List<OfflineMapsActivity.DownloadedRegion> regions,
                                   OnDeleteListener listener) {
        this.regions = regions;
        this.listener = listener;
    }

    public void updateRegions(List<OfflineMapsActivity.DownloadedRegion> regions) {
        this.regions = regions;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_region_downloaded, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        OfflineMapsActivity.DownloadedRegion downloaded = regions.get(position);
        holder.bind(downloaded, listener);
    }

    @Override
    public int getItemCount() {
        return regions.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView nameText;
        TextView sizeText;
        TextView roadDataIndicator;
        TextView mapFileIndicator;
        CheckBox useCheckbox;
        Button deleteButton;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            nameText = itemView.findViewById(R.id.regionName);
            sizeText = itemView.findViewById(R.id.regionSize);
            roadDataIndicator = itemView.findViewById(R.id.roadDataIndicator);
            //mapFileIndicator = itemView.findViewById(R.id.mapFileIndicator);
            useCheckbox = itemView.findViewById(R.id.useCheckbox);
            deleteButton = itemView.findViewById(R.id.deleteButton);
        }

        public void bind(OfflineMapsActivity.DownloadedRegion downloaded, OnDeleteListener listener) {
            nameText.setText(downloaded.region.getFullName());
            sizeText.setText(OSMStorageManager.formatSize(downloaded.sizeBytes));

            // Show road count
            if (roadDataIndicator != null) {
                roadDataIndicator.setVisibility(View.VISIBLE);
                roadDataIndicator.setText(String.format("🛣️ %,d roads", downloaded.roadCount));
            }

            // Show map file status
            if (mapFileIndicator != null) {
                mapFileIndicator.setVisibility(View.VISIBLE);
                if (downloaded.hasMapFile) {
                    mapFileIndicator.setText(String.format("🗺️ Map file: %s",
                            OSMStorageManager.formatSize(downloaded.mapFileSize)));
                } else {
                    mapFileIndicator.setText("⚠️ No map file");
                }
            }

            // Multi-region toggle UI
            OfflineDataManager odm = new OfflineDataManager(itemView.getContext());
            java.util.Set<String> active = odm.getActiveRegionIds();
            boolean isActive = active.contains(downloaded.region.id);

            if (useCheckbox != null) {
                useCheckbox.setOnCheckedChangeListener(null);
                useCheckbox.setChecked(isActive);
                useCheckbox.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean checked) {
                        if (checked) {
                            odm.addActiveRegion(downloaded.region.id);
                            android.widget.Toast.makeText(itemView.getContext(),
                                    "Using " + downloaded.region.getFullName(),
                                    android.widget.Toast.LENGTH_SHORT).show();
                        } else {
                            odm.removeActiveRegion(downloaded.region.id);
                            android.widget.Toast.makeText(itemView.getContext(),
                                    "Removed " + downloaded.region.getFullName(),
                                    android.widget.Toast.LENGTH_SHORT).show();
                        }
                        // Refresh list state
                        ViewParent parent = itemView.getParent();
                        if (parent instanceof RecyclerView) {
                            RecyclerView.Adapter<?> adapter = ((RecyclerView) parent).getAdapter();
                            if (adapter != null) adapter.notifyDataSetChanged();
                        }
                    }
                });
            }

            deleteButton.setOnClickListener(v -> listener.onDelete(downloaded.region));
        }
    }
}