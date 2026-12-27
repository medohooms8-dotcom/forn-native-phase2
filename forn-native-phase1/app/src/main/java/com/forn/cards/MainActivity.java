package com.forn.cards;
import android.net.Uri;
import android.os.Bundle;
import android.text.*;
import android.widget.*;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.room.Room;
import com.forn.cards.databinding.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends AppCompatActivity {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static Db db;
    private ActivityMainBinding ui;
    private Cards adapter;
    private List<Card> all = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (db == null) db = Room.databaseBuilder(getApplicationContext(), Db.class, "forn.db").build();
        ui = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(ui.getRoot());
        adapter = new Cards(this::money, this::edit);
        ui.list.setAdapter(adapter);
        ui.add.setOnClickListener(v -> edit(null));
        var pick = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> { if (uri != null) confirmImport(uri); });
        ui.importBtn.setOnClickListener(v -> pick.launch(new String[]{"*/*"}));
        ui.search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { filter(); }
            public void afterTextChanged(Editable s) {}
        });
    }

    @Override protected void onResume() { super.onResume(); load(); }

    private void say(String text) { Snackbar.make(ui.getRoot(), text, Snackbar.LENGTH_LONG).show(); }

    private void load() {
        IO.execute(() -> {
            Calendar day = Calendar.getInstance();
            day.set(Calendar.HOUR_OF_DAY, 0); day.set(Calendar.MINUTE, 0); day.set(Calendar.SECOND, 0); day.set(Calendar.MILLISECOND, 0);
            int today = db.store().sold(day.getTimeInMillis());
            day.set(Calendar.DAY_OF_MONTH, 1);
            int month = db.store().sold(day.getTimeInMillis());
            List<Card> cards = db.store().cards();
            runOnUiThread(() -> {
                all = cards;
                ui.stats.setText("النهارده: " + today + " رغيف\nالشهر: " + month + " رغيف\nالبطاقات: " + cards.size());
                filter();
            });
        });
    }

    private void filter() {
        String q = ui.search.getText().toString().trim();
        adapter.items.clear();
        for (Card c : all) if ((c.num + " " + c.names + " " + c.phone).contains(q)) adapter.items.add(c);
        adapter.notifyDataSetChanged();
        ui.empty.setVisibility(adapter.items.isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    private static int number(EditText e) {
        String s = e.getText().toString().trim();
        try { return s.isEmpty() ? 0 : Integer.parseInt(s); } catch (NumberFormatException x) { return -1; }
    }

    private void edit(Card old) {
        DialogCardBinding f = DialogCardBinding.inflate(getLayoutInflater());
        if (old != null) {
            f.num.setText(old.num); f.names.setText(old.names); f.phone.setText(old.phone);
            f.daily.setText(String.valueOf(old.daily)); f.balance.setText(String.valueOf(old.balance)); f.off.setChecked(old.off);
        }
        var dialog = new MaterialAlertDialogBuilder(this).setTitle(old == null ? "بطاقة جديدة" : "تعديل البطاقة")
            .setView(f.getRoot()).setPositiveButton("حفظ", null).setNegativeButton("إلغاء", null).show();
        dialog.getButton(-1).setOnClickListener(v -> {
            Card c = new Card();
            c.id = old == null ? "c" + System.currentTimeMillis() : old.id;
            c.num = f.num.getText().toString().trim();
            c.names = f.names.getText().toString().trim();
            c.phone = f.phone.getText().toString().trim();
            c.daily = number(f.daily); c.balance = number(f.balance); c.off = f.off.isChecked();
            c.created = old == null ? new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()) : old.created;
            if (c.num.isEmpty() || c.names.isEmpty() || c.daily < 0 || c.balance < 0) { f.num.setError("اكتب الرقم والاسم وأرقام صحيحة"); return; }
            for (Card x : all) if (x.num.equals(c.num) && !x.id.equals(c.id)) { f.num.setError("الرقم متسجل قبل كده"); return; }
            dialog.dismiss();
            IO.execute(() -> { db.store().put(c); runOnUiThread(this::load); });
        });
    }

    private void money(Card c) {
        EditText amount = new EditText(this);
        amount.setInputType(InputType.TYPE_CLASS_NUMBER);
        amount.setHint("عدد الأرغفة");
        new MaterialAlertDialogBuilder(this).setTitle("بطاقة " + c.num + "، الرصيد " + c.balance).setView(amount)
            .setPositiveButton("صرف", (d, w) -> move(c.id, number(amount), true))
            .setNeutralButton("إضافة رصيد", (d, w) -> move(c.id, number(amount), false))
            .setNegativeButton("إلغاء", null).show();
    }

    private void move(String id, int n, boolean sale) {
        if (n < 1) { say("اكتب عدد صحيح"); return; }
        double price = getSharedPreferences("cfg", 0).getFloat("price", 0.2f);
        IO.execute(() -> {
            String[] result = {""};
            db.runInTransaction(() -> {
                Card c = db.store().card(id);
                if (sale && c.off) result[0] = "البطاقة موقوفة";
                else if (sale && n > c.balance) result[0] = "الرصيد مش مكفي";
                else {
                    c.balance += sale ? -n : n;
                    Txn t = new Txn();
                    t.cardId = id; t.n = n; t.sale = sale; t.price = price; t.t = System.currentTimeMillis();
                    db.store().put(c); db.store().add(t);
                    result[0] = "تم";
                }
            });
            runOnUiThread(() -> { say(result[0]); load(); });
        });
    }

    private void confirmImport(Uri uri) {
        new MaterialAlertDialogBuilder(this).setTitle("استيراد النسخة؟").setMessage("هتمسح البيانات اللي في التطبيق الجديد بس.")
            .setPositiveButton("استيراد", (d, w) -> IO.execute(() -> importFile(uri))).setNegativeButton("إلغاء", null).show();
    }

    private void importFile(Uri uri) {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(getContentResolver().openInputStream(uri), "UTF-8"))) {
            StringBuilder text = new StringBuilder();
            for (String line; (line = in.readLine()) != null; ) text.append(line).append('\n');
            JSONObject root = new JSONObject(text.toString()), cards = root.getJSONObject("cards");
            JSONArray log = root.getJSONArray("log");
            List<Card> newCards = new ArrayList<>();
            List<Txn> newTxns = new ArrayList<>();
            for (Iterator<String> it = cards.keys(); it.hasNext(); ) {
                Card c = new Card();
                c.id = it.next();
                JSONObject o = cards.getJSONObject(c.id);
                JSONArray names = o.getJSONArray("names");
                List<String> list = new ArrayList<>();
                for (int i = 0; i < names.length(); i++) list.add(names.getString(i));
                c.names = TextUtils.join("\n", list);
                c.num = o.getString("num"); c.balance = o.getInt("balance");
                c.phone = o.optString("phone"); c.created = o.optString("created");
                c.daily = o.optInt("daily"); c.off = o.optBoolean("off");
                newCards.add(c);
            }
            for (int i = 0; i < log.length(); i++) {
                JSONObject o = log.getJSONObject(i);
                Txn t = new Txn();
                t.cardId = o.getString("c"); t.n = o.getInt("n"); t.sale = o.getBoolean("sale");
                t.price = o.optDouble("p", 0); t.t = o.getLong("t");
                newTxns.add(t);
            }
            db.runInTransaction(() -> {
                db.store().clearCards(); db.store().clearTxns();
                for (Card c : newCards) db.store().put(c);
                for (Txn t : newTxns) db.store().add(t);
            });
            JSONObject cfg = root.optJSONObject("cfg");
            var prefs = getSharedPreferences("cfg", 0).edit().putString("flour", String.valueOf(root.optJSONArray("flour")));
            if (cfg != null) prefs.putInt("per", cfg.optInt("per", 5)).putFloat("price", (float) cfg.optDouble("price", 0.2));
            prefs.apply();
            runOnUiThread(() -> { say("اتستوردت " + newCards.size() + " بطاقة"); load(); });
        } catch (Exception e) {
            runOnUiThread(() -> say("الملف مش سليم، ومفيش حاجة اتغيرت"));
        }
    }
}
