package net.osmand.aidl.maplayer.point;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.List;
import java.util.Map;

/**
 * AMapPoint for OsmAnd AIDL API.
 */
public class AMapPoint implements Parcelable {
    private String id;
    private String shortName;
    private String fullName;
    private String typeName;
    private int color;
    private double latitude;
    private double longitude;
    private List<String> details;
    private Map<String, String> params;

    public AMapPoint(String id, String shortName, String fullName, String typeName,
                     int color, double latitude, double longitude,
                     List<String> details, Map<String, String> params) {
        this.id = id;
        this.shortName = shortName;
        this.fullName = fullName;
        this.typeName = typeName;
        this.color = color;
        this.latitude = latitude;
        this.longitude = longitude;
        this.details = details;
        this.params = params;
    }

    protected AMapPoint(Parcel in) {
        id = in.readString();
        shortName = in.readString();
        fullName = in.readString();
        typeName = in.readString();
        color = in.readInt();
        latitude = in.readDouble();
        longitude = in.readDouble();
        details = in.createStringArrayList();
        params = new java.util.HashMap<>();
        in.readMap(params, String.class.getClassLoader());
    }

    public static final Creator<AMapPoint> CREATOR = new Creator<AMapPoint>() {
        @Override
        public AMapPoint createFromParcel(Parcel in) {
            return new AMapPoint(in);
        }

        @Override
        public AMapPoint[] newArray(int size) {
            return new AMapPoint[size];
        }
    };

    @Override
    public int describeContents() { return 0; }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(id);
        dest.writeString(shortName);
        dest.writeString(fullName);
        dest.writeString(typeName);
        dest.writeInt(color);
        dest.writeDouble(latitude);
        dest.writeDouble(longitude);
        dest.writeStringList(details);
        dest.writeMap(params);
    }

    // Getters
    public String getId() { return id; }
    public String getShortName() { return shortName; }
    public String getFullName() { return fullName; }
    public String getTypeName() { return typeName; }
    public int getColor() { return color; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public List<String> getDetails() { return details; }
    public Map<String, String> getParams() { return params; }
}
