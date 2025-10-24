package be.kuleuven.gt.grvlfinder.strava.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.strava.model.StravaRoute;

/**
 * Adapter for displaying Strava routes in a ListView.
 * Shows route name, distance, and privacy status.
 */
public class RouteListAdapter extends ArrayAdapter<StravaRoute> {

    public RouteListAdapter(@NonNull Context context, @NonNull List<StravaRoute> routes) {
        super(context, R.layout.list_item_route, routes);
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        ViewHolder holder;

        if (convertView == null) {
            convertView = LayoutInflater.from(getContext())
                    .inflate(R.layout.list_item_route, parent, false);

            holder = new ViewHolder();
            holder.nameText = convertView.findViewById(R.id.routeName);
            holder.detailsText = convertView.findViewById(R.id.routeDetails);

            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        StravaRoute route = getItem(position);
        if (route != null) {
            holder.nameText.setText(route.getName());
            holder.detailsText.setText(String.format("%s • %s",
                    route.getDistanceKm(),
                    route.getPrivacyStatus()));
        }

        return convertView;
    }

    /**
     * ViewHolder pattern for efficient view recycling
     */
    private static class ViewHolder {
        TextView nameText;
        TextView detailsText;
    }
}