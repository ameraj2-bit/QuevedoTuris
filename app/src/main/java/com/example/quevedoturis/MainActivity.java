package com.example.quevedoturis;

import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.android.volley.Request;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.JsonArrayRequest;
import com.android.volley.toolbox.JsonObjectRequest;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.Circle;
import com.google.android.gms.maps.model.CircleOptions;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.slider.Slider;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements OnMapReadyCallback {

    private GoogleMap mapa;
    private double lat = -1.0123899038933037;
    private double lng = -79.46922232877745;
    private float radio = 500f; // Ahora en metros (default 500m)
    private Circle circulo = null;
    private ArrayList<Marker> markers = new ArrayList<>();

    private String categoriaSeleccionadaId = null; // null = todas
    private String subcategoriaSeleccionadaId = null; // null = todas
    private JSONArray listaLugaresActual;

    private TextView tvLat, tvLng;
    private Slider sliderRadio;
    private Spinner spinnerCategoria, spinnerSubcategoria;

    private final String BASE_URL = "http://35.153.103.86/turismo10022025/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        tvLat = findViewById(R.id.tvLat);
        tvLng = findViewById(R.id.tvLng);
        sliderRadio = findViewById(R.id.sliderRadio);
        spinnerCategoria = findViewById(R.id.spinnerCategoria);
        spinnerSubcategoria = findViewById(R.id.spinnerSubcategoria);

        // Configurar fragmento del mapa
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        // Listener del Slider
        sliderRadio.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(@NonNull Slider slider) {}

            @Override
            public void onStopTrackingTouch(@NonNull Slider slider) {
                radio = slider.getValue();
                actualizarCirculo();
                cargarLugares();
            }
        });

        // Cargar categorías iniciales
        cargarCategorias();

        // Listeners de los Spinners
        spinnerCategoria.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                ComboItem item = (ComboItem) parent.getItemAtPosition(position);
                categoriaSeleccionadaId = item.id;
                
                if (categoriaSeleccionadaId == null) {
                    // Si es "Todas", limpiar subcategorías
                    ArrayList<ComboItem> list = new ArrayList<>();
                    list.add(new ComboItem(null, "Todas"));
                    ArrayAdapter<ComboItem> adapter = new ArrayAdapter<>(MainActivity.this, android.R.layout.simple_spinner_item, list);
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                    spinnerSubcategoria.setAdapter(adapter);
                    subcategoriaSeleccionadaId = null;
                } else {
                    cargarSubcategorias(categoriaSeleccionadaId);
                }
                cargarLugares();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        spinnerSubcategoria.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                ComboItem item = (ComboItem) parent.getItemAtPosition(position);
                subcategoriaSeleccionadaId = item.id;
                filtrarYPintarMarcadores();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mapa = googleMap;

        // Mostrar coordenadas iniciales de inmediato
        tvLat.setText(String.format(Locale.US, "%.6f", lat));
        tvLng.setText(String.format(Locale.US, "%.6f", lng));

        // Configuración inicial del mapa
        LatLng inicial = new LatLng(lat, lng);
        mapa.moveCamera(CameraUpdateFactory.newLatLngZoom(inicial, 15));

        // Listener cuando el mapa deja de moverse
        mapa.setOnCameraIdleListener(new GoogleMap.OnCameraIdleListener() {
            @Override
            public void onCameraIdle() {
                LatLng center = mapa.getCameraPosition().target;
                lat = center.latitude;
                lng = center.longitude;

                tvLat.setText(String.format(Locale.US, "%.6f", lat));
                tvLng.setText(String.format(Locale.US, "%.6f", lng));

                actualizarCirculo();
                cargarLugares();
            }
        });

        mapa.setOnMarkerClickListener(new GoogleMap.OnMarkerClickListener() {
            @Override
            public boolean onMarkerClick(@NonNull Marker marker) {
                marker.showInfoWindow();
                return true;
            }
        });

        actualizarCirculo();
        cargarLugares();
    }

    private void actualizarCirculo() {
        if (mapa == null) return;
        if (circulo != null) circulo.remove();

        CircleOptions circleOptions = new CircleOptions()
                .center(new LatLng(lat, lng))
                .radius(radio) // radio ya está en metros
                .strokeColor(Color.RED)
                .fillColor(Color.argb(50, 150, 50, 50));
        circulo = mapa.addCircle(circleOptions);
    }

    private void cargarCategorias() {
        String url = BASE_URL + "categoria/getlistadoCB";
        JsonArrayRequest request = new JsonArrayRequest(Request.Method.GET, url, null,
                new Response.Listener<JSONArray>() {
                    @Override
                    public void onResponse(JSONArray response) {
                        ArrayList<ComboItem> list = new ArrayList<>();
                        list.add(new ComboItem(null, "Todas"));
                        try {
                            for (int i = 0; i < response.length(); i++) {
                                JSONObject obj = response.getJSONObject(i);
                                list.add(new ComboItem(obj.getString("id"), obj.getString("descripcion")));
                            }
                        } catch (JSONException e) {
                            e.printStackTrace();
                        }
                        ArrayAdapter<ComboItem> adapter = new ArrayAdapter<>(MainActivity.this, android.R.layout.simple_spinner_item, list);
                        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                        spinnerCategoria.setAdapter(adapter);
                    }
                },
                new Response.ErrorListener() {
                    @Override
                    public void onErrorResponse(VolleyError error) {
                        String msg = "Error cargando categorías: " + error.getMessage();
                        if (error.networkResponse != null) {
                            msg += " (Status: " + error.networkResponse.statusCode + ")";
                        }
                        Log.e("VOLLEY_ERROR", msg, error);
                        Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                    }
                });
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void cargarSubcategorias(String idc) {
        String url = BASE_URL + "subcategoria/getlistadoCB/" + idc;
        JsonArrayRequest request = new JsonArrayRequest(Request.Method.GET, url, null,
                new Response.Listener<JSONArray>() {
                    @Override
                    public void onResponse(JSONArray response) {
                        ArrayList<ComboItem> list = new ArrayList<>();
                        list.add(new ComboItem(null, "Todas"));
                        try {
                            for (int i = 0; i < response.length(); i++) {
                                JSONObject obj = response.getJSONObject(i);
                                list.add(new ComboItem(obj.getString("id"), obj.getString("descripcion")));
                            }
                        } catch (JSONException e) {
                            e.printStackTrace();
                        }
                        ArrayAdapter<ComboItem> adapter = new ArrayAdapter<>(MainActivity.this, android.R.layout.simple_spinner_item, list);
                        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                        spinnerSubcategoria.setAdapter(adapter);
                    }
                },
                new Response.ErrorListener() {
                    @Override
                    public void onErrorResponse(VolleyError error) {
                        String msg = "Error cargando subcategorías: " + error.getMessage();
                        if (error.networkResponse != null) {
                            msg += " (Status: " + error.networkResponse.statusCode + ")";
                        }
                        Log.e("VOLLEY_ERROR", msg, error);
                        Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                    }
                });
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void cargarLugares() {
        // radio / 1000.0 para convertir metros a kilómetros para la API
        String url = BASE_URL + "lugar_turistico/json_getlistadoMapa?lat=" + lat + "&lng=" + lng + "&radio=" + (radio / 1000.0);

        if (categoriaSeleccionadaId != null) {
            url += "&categoria_id=" + categoriaSeleccionadaId;
        }
        if (subcategoriaSeleccionadaId != null) {
            url += "&subcategoria_id=" + subcategoriaSeleccionadaId;
        }

        JsonObjectRequest request = new JsonObjectRequest(Request.Method.GET, url, null,
                new Response.Listener<JSONObject>() {
                    @Override
                    public void onResponse(JSONObject response) {
                        try {
                            listaLugaresActual = response.getJSONArray("data");
                            filtrarYPintarMarcadores();
                        } catch (JSONException e) {
                            e.printStackTrace();
                        }
                    }
                },
                new Response.ErrorListener() {
                    @Override
                    public void onErrorResponse(VolleyError error) {
                        String msg = "Error cargando lugares: " + error.getMessage();
                        if (error.networkResponse != null) {
                            msg += " (Status: " + error.networkResponse.statusCode + ")";
                        }
                        Log.e("VOLLEY_ERROR", msg, error);
                        Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                    }
                });
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void filtrarYPintarMarcadores() {
        if (mapa == null || listaLugaresActual == null) return;

        // Limpiar marcadores previos
        for (Marker m : markers) m.remove();
        markers.clear();

        try {
            for (int i = 0; i < listaLugaresActual.length(); i++) {
                JSONObject lugar = listaLugaresActual.getJSONObject(i);

                String catId = lugar.getString("categoria_id");
                String subCatId = lugar.getString("subcategoria_id");

                // Filtro manual en Java para asegurar que funcione aunque el server lo ignore
                boolean coincideCat = (categoriaSeleccionadaId == null || catId.equals(categoriaSeleccionadaId));
                boolean coincideSub = (subcategoriaSeleccionadaId == null || subCatId.equals(subcategoriaSeleccionadaId));

                if (coincideCat && coincideSub) {
                    double lLat = lugar.getDouble("lat");
                    double lLng = lugar.getDouble("lng");
                    String nombre = lugar.getString("nombre");
                    String snippet = lugar.getString("categoria") + " - " + lugar.getString("subcategoria");

                    Marker m = mapa.addMarker(new MarkerOptions()
                            .position(new LatLng(lLat, lLng))
                            .title(nombre)
                            .snippet(snippet));
                    markers.add(m);
                }
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }
}
