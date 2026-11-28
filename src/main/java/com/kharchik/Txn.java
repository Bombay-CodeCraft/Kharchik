package com.kharchik;

import java.time.LocalDate;

/** One income or expense entry. type is "INCOME" or "EXPENSE". */
public record Txn(long id, LocalDate date, String type, String category, double amount, String note) {
}
