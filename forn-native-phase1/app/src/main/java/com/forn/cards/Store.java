package com.forn.cards;
import androidx.room.*;
import java.util.List;
@Dao
public interface Store {
    @Query("SELECT * FROM Card ORDER BY CAST(num AS INTEGER)") List<Card> cards();
    @Query("SELECT * FROM Card WHERE id = :id") Card card(String id);
    @Insert(onConflict = OnConflictStrategy.REPLACE) void put(Card c);
    @Insert void add(Txn t);
    @Query("SELECT COALESCE(SUM(n),0) FROM Txn WHERE sale = 1 AND t >= :from") int sold(long from);
    @Query("DELETE FROM Card") void clearCards();
    @Query("DELETE FROM Txn") void clearTxns();
}
