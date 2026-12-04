package ro.example.lifecyclejava;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ThirdActivity extends LifecycleLoggingActivity {
    public static final String EXTRA_ARICI_LIST = "ro.example.lifecyclejava.EXTRA_ARICI_LIST";
    public static final String EXTRA_SHOW_ARICI_LIST = "ro.example.lifecyclejava.EXTRA_SHOW_ARICI_LIST";
    private static final String STATE_ARICI_LIST = "state_arici_list";
    private static final String STATE_EDITING_POSITION = "state_editing_position";
    private static final int REQUEST_EDIT_ARICI = 12;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ExecutorService databaseExecutor;
    private int firstValue;
    private int secondValue;
    private boolean showingAriciList;
    private ArrayList<AriciIIC> ariciList = new ArrayList<>();
    private AriciAdapter ariciAdapter;
    private TextView ariciCount;
    private ListView ariciListView;
    private int editingPosition = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_third);
        databaseExecutor = Executors.newSingleThreadExecutor();

        Bundle received = getIntent().getExtras();
        showingAriciList = received != null && received.getBoolean(EXTRA_SHOW_ARICI_LIST, false);

        ListView listView = findViewById(R.id.list_arici);
        TextView emptyView = findViewById(R.id.text_list_empty);
        ariciCount = findViewById(R.id.text_list_count);
        Button actionButton = findViewById(R.id.button_return_to_second);

        if (showingAriciList) {
            initializeAriciList(received, savedInstanceState);
            showAriciList(listView, emptyView, actionButton);
            return;
        }

        showLegacyMessageFlow(received, listView, emptyView, actionButton);
    }

    private void initializeAriciList(Bundle received, Bundle savedInstanceState) {
        if (savedInstanceState != null) {
            editingPosition = savedInstanceState.getInt(STATE_EDITING_POSITION, -1);
        }
        ArrayList<AriciIIC> restoredList = getAriciList(savedInstanceState, STATE_ARICI_LIST);
        if (restoredList != null) {
            ariciList = restoredList;
        } else {
            ArrayList<AriciIIC> passedList = getAriciList(received, EXTRA_ARICI_LIST);
            if (passedList != null) {
                ariciList = passedList;
            }
        }
    }

    private void showAriciList(ListView listView, TextView emptyView, Button actionButton) {
        TextView title = findViewById(R.id.text_third_title);
        title.setText(R.string.list_title);

        ariciListView = listView;
        ariciAdapter = new AriciAdapter(this, ariciList);
        listView.setAdapter(ariciAdapter);
        listView.setEmptyView(emptyView);
        updateAriciCount();

        listView.setOnItemClickListener((parent, view, position, id) -> openEditForm(position));
        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            deleteAriciFromDatabase(position);
            return true;
        });

        actionButton.setText(R.string.back_to_collection);
        actionButton.setOnClickListener(view -> finishAriciList());
        loadAriciFromDatabase();
    }

    private void loadAriciFromDatabase() {
        databaseExecutor.execute(() -> {
            try {
                List<AriciIIC> savedArici = AriciDatabase.getInstance(getApplicationContext())
                        .ariciDao()
                        .selectAll();
                mainHandler.post(() -> {
                    ariciList.clear();
                    ariciList.addAll(savedArici);
                    ariciAdapter.notifyDataSetChanged();
                    updateAriciCount();
                });
            } catch (Exception exception) {
                mainHandler.post(() -> Toast.makeText(
                        this,
                        "Nu am putut citi aricii din baza de date.",
                        Toast.LENGTH_LONG
                ).show());
            }
        });
    }

    private void openEditForm(int position) {
        if (position < 0 || position >= ariciList.size()) {
            return;
        }

        int selectedId = ariciList.get(position).getId();
        ariciListView.setEnabled(false);
        databaseExecutor.execute(() -> {
            try {
                AriciIIC selectedArici = AriciDatabase.getInstance(getApplicationContext())
                        .ariciDao()
                        .selectById(selectedId);
                mainHandler.post(() -> {
                    ariciListView.setEnabled(true);
                    if (selectedArici == null) {
                        Toast.makeText(this, "Ariciul nu mai există în baza de date.", Toast.LENGTH_SHORT).show();
                        loadAriciFromDatabase();
                        return;
                    }

                    editingPosition = findPositionById(selectedArici.getId());
                    if (editingPosition < 0) {
                        return;
                    }
                    Bundle editData = new Bundle();
                    editData.putParcelable(AddAriciActivity.EXTRA_ARICI, selectedArici);

                    Intent intent = new Intent(this, AddAriciActivity.class);
                    intent.putExtras(editData);
                    startActivityForResult(intent, REQUEST_EDIT_ARICI);
                });
            } catch (Exception exception) {
                mainHandler.post(() -> {
                    ariciListView.setEnabled(true);
                    Toast.makeText(this, "Nu am putut încărca ariciul selectat.", Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void deleteAriciFromDatabase(int position) {
        if (position < 0 || position >= ariciList.size()) {
            return;
        }

        AriciIIC selectedArici = ariciList.get(position);
        ariciListView.setEnabled(false);
        databaseExecutor.execute(() -> {
            try {
                int deletedRows = AriciDatabase.getInstance(getApplicationContext())
                        .ariciDao()
                        .delete(selectedArici);
                mainHandler.post(() -> {
                    ariciListView.setEnabled(true);
                    int currentPosition = findPositionById(selectedArici.getId());
                    if (deletedRows > 0 && currentPosition >= 0) {
                        ariciList.remove(currentPosition);
                        ariciAdapter.notifyDataSetChanged();
                        updateAriciCount();
                        Toast.makeText(
                                this,
                                "Arici șters: " + selectedArici.getNume(),
                                Toast.LENGTH_LONG
                        ).show();
                    } else {
                        Toast.makeText(this, "Ariciul nu a fost găsit în baza de date.", Toast.LENGTH_SHORT).show();
                        loadAriciFromDatabase();
                    }
                });
            } catch (Exception exception) {
                mainHandler.post(() -> {
                    ariciListView.setEnabled(true);
                    Toast.makeText(this, "Nu am putut șterge ariciul.", Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private int findPositionById(int id) {
        for (int position = 0; position < ariciList.size(); position++) {
            if (ariciList.get(position).getId() == id) {
                return position;
            }
        }
        return -1;
    }

    private void showLegacyMessageFlow(Bundle received, ListView listView,
                                       TextView emptyView, Button actionButton) {
        listView.setVisibility(View.GONE);
        emptyView.setVisibility(View.GONE);
        ariciCount.setVisibility(View.GONE);

        String message = "Nu a fost primit niciun mesaj.";
        if (received != null) {
            message = received.getString(SecondActivity.EXTRA_MESSAGE, message);
            firstValue = received.getInt(SecondActivity.EXTRA_FIRST_VALUE, 0);
            secondValue = received.getInt(SecondActivity.EXTRA_SECOND_VALUE, 0);
        }

        TextView title = findViewById(R.id.text_third_title);
        title.setText(R.string.legacy_third_title);

        Toast.makeText(
                this,
                message + " Valorile primite sunt " + firstValue + " și " + secondValue + ".",
                Toast.LENGTH_LONG
        ).show();

        actionButton.setText(R.string.legacy_return_button);
        actionButton.setOnClickListener(view -> sendResultToSecondActivity());
    }

    private void updateAriciCount() {
        ariciCount.setText(getString(R.string.arici_count, ariciList.size()));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_EDIT_ARICI) {
            return;
        }

        if (resultCode == RESULT_OK && data != null) {
            AriciIIC editedArici = getParcelable(data.getExtras(), AddAriciActivity.EXTRA_ARICI);
            if (editedArici != null) {
                int position = findPositionById(editedArici.getId());
                if (position >= 0) {
                    ariciList.set(position, editedArici);
                    ariciAdapter.notifyDataSetChanged();
                    updateAriciCount();
                    Toast.makeText(this, R.string.arici_updated, Toast.LENGTH_SHORT).show();
                } else {
                    loadAriciFromDatabase();
                }
            }
        }
        editingPosition = -1;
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
        if (showingAriciList) {
            outState.putParcelableArrayList(STATE_ARICI_LIST, ariciList);
            outState.putInt(STATE_EDITING_POSITION, editingPosition);
        }
        super.onSaveInstanceState(outState);
    }

    private void sendResultToSecondActivity() {
        Bundle reply = new Bundle();
        reply.putString(SecondActivity.EXTRA_REPLY_MESSAGE, "Mesaj de la activitatea a treia:");
        reply.putInt(SecondActivity.EXTRA_SUM, firstValue + secondValue);

        Intent result = new Intent();
        result.putExtras(reply);
        setResult(RESULT_OK, result);
        finish();
    }

    private void finishAriciList() {
        Bundle resultBundle = new Bundle();
        resultBundle.putParcelableArrayList(EXTRA_ARICI_LIST, ariciList);
        Intent result = new Intent();
        result.putExtras(resultBundle);
        setResult(RESULT_OK, result);
        finish();
    }

    @Override
    protected void onDestroy() {
        if (databaseExecutor != null) {
            databaseExecutor.shutdownNow();
        }
        mainHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (showingAriciList) {
            finishAriciList();
        } else {
            super.onBackPressed();
        }
    }
}
