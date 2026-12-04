package ro.example.lifecyclejava;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ro.example.weather.WeatherActivity;

public class MainActivity extends LifecycleLoggingActivity {
    private static final int REQUEST_ADD_ARICI = 10;
    private static final int REQUEST_ARICI_LIST = 11;
    private static final String STATE_ARICI_LIST = "state_arici_list";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ExecutorService databaseExecutor;
    private TextView ariciDetails;
    private ArrayList<AriciIIC> ariciList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        databaseExecutor = Executors.newSingleThreadExecutor();
        if (savedInstanceState != null) {
            ArrayList<AriciIIC> savedList = getAriciList(savedInstanceState, STATE_ARICI_LIST);
            if (savedList != null) {
                ariciList = savedList;
            }
        }

        ariciDetails = findViewById(R.id.text_arici_details);
        Button addButton = findViewById(R.id.button_add_arici);
        addButton.setOnClickListener(view ->
                startActivityForResult(
                        new Intent(MainActivity.this, AddAriciActivity.class),
                        REQUEST_ADD_ARICI
                ));

        Button listButton = findViewById(R.id.button_view_arici_list);
        listButton.setOnClickListener(view -> openAriciList());

        Button galleryButton = findViewById(R.id.button_open_hedgehog_gallery);
        galleryButton.setOnClickListener(view ->
                startActivity(new Intent(MainActivity.this, HedgehogGalleryActivity.class)));

        Button weatherButton = findViewById(R.id.button_open_weather);
        weatherButton.setOnClickListener(view ->
                startActivity(new Intent(MainActivity.this, WeatherActivity.class)));

        updateAriciPreview();
        refreshAriciFromDatabase();
    }

    private void refreshAriciFromDatabase() {
        databaseExecutor.execute(() -> {
            try {
                List<AriciIIC> savedArici = AriciDatabase.getInstance(getApplicationContext())
                        .ariciDao()
                        .selectAll();
                mainHandler.post(() -> {
                    ariciList = new ArrayList<>(savedArici);
                    updateAriciPreview();
                });
            } catch (Exception exception) {
                mainHandler.post(() -> Toast.makeText(
                        this,
                        "Nu am putut încărca aricii salvați.",
                        Toast.LENGTH_LONG
                ).show());
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null) {
            return;
        }

        if (requestCode == REQUEST_ADD_ARICI) {
            AriciIIC arici = getParcelable(data.getExtras(), AddAriciActivity.EXTRA_ARICI);
            if (arici == null) {
                Toast.makeText(this, "Nu au fost primite datele ariciului.", Toast.LENGTH_SHORT).show();
                return;
            }

            refreshAriciFromDatabase();
            Toast.makeText(this, "Ariciul „" + arici.getNume() + "” a fost adăugat.", Toast.LENGTH_LONG).show();
        } else if (requestCode == REQUEST_ARICI_LIST) {
            ArrayList<AriciIIC> updatedList = getAriciList(data.getExtras(), ThirdActivity.EXTRA_ARICI_LIST);
            if (updatedList != null) {
                ariciList = updatedList;
                updateAriciPreview();
            } else {
                refreshAriciFromDatabase();
            }
        }
    }

    private void openAriciList() {
        Bundle bundle = new Bundle();
        bundle.putParcelableArrayList(ThirdActivity.EXTRA_ARICI_LIST, ariciList);
        bundle.putBoolean(ThirdActivity.EXTRA_SHOW_ARICI_LIST, true);

        Intent intent = new Intent(MainActivity.this, ThirdActivity.class);
        intent.putExtras(bundle);
        startActivityForResult(intent, REQUEST_ARICI_LIST);
    }

    private void updateAriciPreview() {
        if (ariciDetails == null) {
            return;
        }
        if (ariciList.isEmpty()) {
            ariciDetails.setText(R.string.empty_collection);
            return;
        }

        AriciIIC latestArici = ariciList.get(0);
        ariciDetails.setText(getString(R.string.arici_count, ariciList.size())
                + "\n\n" + latestArici.toDisplayText());
    }

    private AriciIIC getParcelable(Bundle bundle, String key) {
        if (bundle == null) {
            return null;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return bundle.getParcelable(key, AriciIIC.class);
        }
        return bundle.getParcelable(key);
    }

    private ArrayList<AriciIIC> getAriciList(Bundle bundle, String key) {
        if (bundle == null) {
            return null;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return bundle.getParcelableArrayList(key, AriciIIC.class);
        }
        return bundle.getParcelableArrayList(key);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putParcelableArrayList(STATE_ARICI_LIST, ariciList);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        if (databaseExecutor != null) {
            databaseExecutor.shutdownNow();
        }
        super.onDestroy();
    }
}