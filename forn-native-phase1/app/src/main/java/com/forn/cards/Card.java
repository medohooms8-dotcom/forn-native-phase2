package com.forn.cards;
import androidx.annotation.NonNull;
import androidx.room.*;
@Entity
public class Card {
    @PrimaryKey @NonNull public String id = "";
    public String num, names, phone, created;
    public int balance, daily;
    public boolean off;
}
