package com.forn.cards;
import android.view.*;
import androidx.recyclerview.widget.RecyclerView;
import com.forn.cards.databinding.ItemCardBinding;
import java.util.*;
import java.util.function.Consumer;
class Cards extends RecyclerView.Adapter<Cards.Holder> {
    final List<Card> items = new ArrayList<>();
    private final Consumer<Card> tap, hold;
    Cards(Consumer<Card> tap, Consumer<Card> hold) { this.tap = tap; this.hold = hold; }
    static class Holder extends RecyclerView.ViewHolder {
        final ItemCardBinding b;
        Holder(ItemCardBinding b) { super(b.getRoot()); this.b = b; }
    }
    @Override public Holder onCreateViewHolder(ViewGroup p, int type) {
        return new Holder(ItemCardBinding.inflate(LayoutInflater.from(p.getContext()), p, false));
    }
    @Override public int getItemCount() { return items.size(); }
    @Override public void onBindViewHolder(Holder h, int i) {
        Card c = items.get(i);
        h.b.title.setText("بطاقة " + c.num + (c.off ? " (موقوفة)" : ""));
        h.b.info.setText(c.names.replace("\n", "، ") + (c.phone.isEmpty() ? "" : "\n" + c.phone));
        h.b.balance.setText(c.balance + " رغيف");
        h.itemView.setOnClickListener(v -> tap.accept(c));
        h.itemView.setOnLongClickListener(v -> { hold.accept(c); return true; });
    }
}
