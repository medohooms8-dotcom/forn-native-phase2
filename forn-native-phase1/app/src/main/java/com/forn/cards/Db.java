package com.forn.cards;
import androidx.room.*;
@Database(entities = {Card.class, Txn.class}, version = 1, exportSchema = false)
public abstract class Db extends RoomDatabase {
    public abstract Store store();
}
