package com.forn.cards;
import androidx.room.*;
@Entity
public class Txn {
    @PrimaryKey(autoGenerate = true) public long id;
    public String cardId;
    public int n;
    public boolean sale;
    public double price;
    public long t;
}
