package com.example.myapplication;

import android.Manifest;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.OutputStream;

public class MainActivity extends AppCompatActivity implements LocationListener {

    private static final int REQ_FINE = 1;

    TextView bestprovider, longitude, latitude, archivaldata, text_network, text_gps;

    LocationManager locationManager;
    Criteria criteria;
    Location location;

    MapView osm;
    MapController mapController;
    Marker marker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        Configuration.getInstance().setUserAgentValue(getPackageName());

        bestprovider = findViewById(R.id.bestprovider);
        longitude = findViewById(R.id.longitude);
        latitude = findViewById(R.id.latitude);
        archivaldata = findViewById(R.id.archival_data);
        text_network = findViewById(R.id.text_network);
        text_gps = findViewById(R.id.text_gps);

        criteria = new Criteria();
        criteria.setAccuracy(Criteria.ACCURACY_FINE);

        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        osm = findViewById(R.id.osm);
        osm.setMultiTouchControls(true);
        mapController = (MapController) osm.getController();
        mapController.setZoom(15);

        updateNetworkStatus();
        requestPermissions();
    }

    private void requestPermissions() {
        if (ActivityCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    REQ_FINE);
            return;
        }
        startGPS();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_FINE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startGPS();
            } else {
                Toast.makeText(this, "Odmowa uprawnień. Lokalizacja nie będzie działać.", Toast.LENGTH_LONG).show();
            }
        }
    }


    private void startGPS() {
        String provider = locationManager.getBestProvider(criteria, true);
        if (provider == null) {
            Toast.makeText(this, "Brak providera GPS", Toast.LENGTH_LONG).show();
            return;
        }

        bestprovider.setText("Best provider: " + provider);

        if (ActivityCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            return;

        location = locationManager.getLastKnownLocation(provider);
        if (location != null) updateUI(location);

        locationManager.requestLocationUpdates(provider, 1000, 1, this);
    }

    private void updateUI(Location loc) {
        double lat = loc.getLatitude();
        double lon = loc.getLongitude();

        latitude.setText("Latitude: " + lat);
        longitude.setText("Longitude: " + lon);

        text_gps.setText("GPS: OK");
        text_gps.setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_dark));

        GeoPoint point = new GeoPoint(lat, lon);
        mapController.setCenter(point);
        addMarkerToMap(point);
    }

    private void addMarkerToMap(GeoPoint point) {
        if (marker == null) {
            marker = new Marker(osm);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setIcon(ContextCompat.getDrawable(this,
                    R.drawable.baseline_person_pin_circle_24));
            marker.setTitle("My position");
            osm.getOverlays().add(marker);
        }
        marker.setPosition(point);
        osm.invalidate();
    }

    @Override
    public void onLocationChanged(@NonNull Location loc) {
        location = loc;
        updateUI(loc);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            startGPS();
        }
        osm.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (ActivityCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationManager.removeUpdates(this);
        }
        osm.onPause();
    }

    private void updateNetworkStatus() {
        ConnectivityManager cm =
                (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);

        NetworkInfo net = cm.getActiveNetworkInfo();
        boolean connected = net != null && net.isConnected();

        text_network.setText(connected ? "Network: OK" : "Network: OFF");
        text_network.setTextColor(ContextCompat.getColor(this,
                connected ? android.R.color.holo_green_dark : android.R.color.holo_red_dark));
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.top_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {

        if (item.getItemId() == R.id.menu_sms) sendSMS();
        else if (item.getItemId() == R.id.menu_save) saveMap();
        else if (item.getItemId() == R.id.menu_share) shareCoordinates();

        return super.onOptionsItemSelected(item);
    }

    private void sendSMS() {
        if (location == null) {
            Toast.makeText(this, "Brak lokalizacji. Poczekaj na sygnał GPS.", Toast.LENGTH_LONG).show();
            return;
        }

        String text = "Koordynaty: Lat: " + location.getLatitude()
                + ", Lon: " + location.getLongitude();

        Intent sms = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"));
        sms.putExtra("sms_body", text);
        startActivity(sms);
    }

    private void shareCoordinates() {
        if (location == null) {
            Toast.makeText(this, "Brak lokalizacji. Poczekaj na sygnał GPS.", Toast.LENGTH_LONG).show();
            return;
        }

        String text = "Latitude: " + location.getLatitude()
                + "\nLongitude: " + location.getLongitude();

        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(send, "Udostępnij"));
    }

    private void saveMap() {
        try {
            Bitmap bitmap = Bitmap.createBitmap(osm.getWidth(), osm.getHeight(),
                    Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            osm.draw(canvas);

            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME,
                    "mapa_" + System.currentTimeMillis() + ".jpg");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");

            Uri uri = getContentResolver()
                    .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new Exception("URI null");

            OutputStream out = getContentResolver().openOutputStream(uri);
            if (out == null) throw new Exception("Stream null");

            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
            out.close();

            Toast.makeText(this, "Zapisano mapę do Zdjęć (Galeria)", Toast.LENGTH_LONG).show();

        } catch (Exception e) {
            Toast.makeText(this, "Błąd zapisu mapy: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}