package com.personalfinance.model;

import com.personalfinance.service.CategoryService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class WalletTest {
    @Test
    void walletAndServiceUseSameCategoryComparison() {
        String name = "  еДа\t";
        Wallet wallet = new Wallet();
        CategoryService service = new CategoryService();
        Category category = new Category(TransactionType.EXPENSE, "Еда");
        service.addCategory(wallet, category);

        assertSame(category, wallet.findCategory(name, TransactionType.EXPENSE));
        assertSame(category, service.findCategory(wallet, name, TransactionType.EXPENSE));
        assertThrows(IllegalArgumentException.class,
                () -> wallet.addCategory(new Category(TransactionType.EXPENSE, name)));
        assertThrows(IllegalArgumentException.class,
                () -> service.addCategory(wallet, new Category(TransactionType.EXPENSE, name)));
        wallet.addCategory(new Category(TransactionType.INCOME, name));
        assertEquals(2, wallet.getCategories().size());

        Category draft = new Category(TransactionType.EXPENSE, "Черновик");
        wallet.addCategory(draft);
        Category updated = service.updateCategory(wallet, " черновик ", TransactionType.EXPENSE,
                " Подарки ", TransactionType.INCOME);
        assertEquals("Подарки", updated.getName());
        assertEquals(TransactionType.INCOME, updated.getType());
        assertNull(wallet.findCategory("Черновик", TransactionType.EXPENSE));
        service.removeCategory(wallet, " подарки ", TransactionType.INCOME);
        assertEquals(2, wallet.getCategories().size());
    }

    @Test
    void budgetLookupAndCategoryExpensesUseSameComparison() {
        String name = "  еДа\t";
        Wallet wallet = new Wallet();
        Category category = new Category(TransactionType.EXPENSE, "Еда");
        wallet.addCategory(category);
        wallet.addBudget(new Budget(category, new BigDecimal("100.00")));
        wallet.addTransaction(new Transaction(new BigDecimal("25.50"), TransactionType.EXPENSE, name));
        wallet.addTransaction(new Transaction(new BigDecimal("5.25"), TransactionType.EXPENSE, " ЕДА "));
        wallet.addTransaction(new Transaction(new BigDecimal("500.00"), TransactionType.INCOME, "еда"));

        assertEquals(new BigDecimal("30.75"), wallet.getExpensesByCategory(name));
        assertEquals(new BigDecimal("69.25"), wallet.getRemainingBudget(name));
        assertEquals(new BigDecimal("469.25"), wallet.getBalance());
        assertFalse(wallet.isBudgetExceeded(name));
        assertThrows(IllegalArgumentException.class,
                () -> wallet.addBudget(new Budget(new Category(TransactionType.EXPENSE, name), BigDecimal.TEN)));
        assertEquals(1, wallet.getBudgets().size());
    }

    @Test
    void walletRejectsOrphanBudgetsAndProtectsUsedCategories() {
        Wallet wallet = new Wallet();
        Category expense = new Category(TransactionType.EXPENSE, "Еда");
        Category income = new Category(TransactionType.INCOME, "Еда");
        Budget budget = new Budget(new Category(TransactionType.EXPENSE, " еДА "), BigDecimal.TEN);

        assertThrows(IllegalArgumentException.class, () -> wallet.addBudget(budget));
        wallet.addCategory(income);
        assertThrows(IllegalArgumentException.class, () -> wallet.addBudget(budget));
        assertTrue(wallet.getBudgets().isEmpty());

        wallet.addCategory(expense);
        wallet.addBudget(budget);
        assertThrows(IllegalStateException.class, () -> wallet.removeCategory(expense));
        assertThrows(IllegalStateException.class,
                () -> wallet.updateCategory(expense, "Другие доходы", TransactionType.INCOME));
        assertSame(budget, wallet.getBudgets().get("еДА"));
        assertSame(expense, wallet.findCategory("Еда", TransactionType.EXPENSE));

        wallet.removeCategory(income);
        assertEquals(1, wallet.getCategories().size());
        Category salary = new Category(TransactionType.INCOME, "Зарплата");
        wallet.addCategory(salary);
        wallet.addTransaction(new Transaction(BigDecimal.ONE, TransactionType.INCOME, " зарплата "));
        assertThrows(IllegalStateException.class, () -> wallet.removeCategory(salary));
        assertThrows(IllegalStateException.class,
                () -> new CategoryService().removeCategory(wallet, "ЗАРПЛАТА", TransactionType.INCOME));
        assertThrows(IllegalStateException.class,
                () -> wallet.updateCategory(salary, "Другие расходы", TransactionType.EXPENSE));
        assertThrows(IllegalArgumentException.class, () -> wallet.removeCategory(null));
        assertEquals(BigDecimal.ONE, wallet.getBalance());
    }

    @Test
    void renamePreservesHistoryBudgetAndBalanceAndRejectsInvalidUpdates() {
        Wallet wallet = new Wallet();
        Category expense = new Category(TransactionType.EXPENSE, "Еда");
        wallet.addCategory(expense);
        wallet.addCategory(new Category(TransactionType.INCOME, "Еда"));
        wallet.addCategory(new Category(TransactionType.EXPENSE, "Транспорт"));
        wallet.addBudget(new Budget(expense, new BigDecimal("100.00")));
        LocalDateTime date = LocalDateTime.of(2020, 2, 29, 12, 30, 0, 123456789);
        Transaction income = new Transaction(new BigDecimal("50.00"), TransactionType.INCOME, "ЕДА", date);
        wallet.addTransaction(income);
        wallet.addTransaction(new Transaction(new BigDecimal("25.00"), TransactionType.EXPENSE, " еДа ", date));

        Category renamed = new CategoryService().updateCategory(wallet, " ЕДА ", TransactionType.EXPENSE,
                " Продукты ", TransactionType.EXPENSE);
        assertEquals("Продукты", renamed.getName());
        assertNull(wallet.findCategory("Еда", TransactionType.EXPENSE));
        assertSame(renamed, wallet.findCategory("продукты", TransactionType.EXPENSE));
        assertSame(income, wallet.getTransactions().getFirst());
        Transaction expenseTransaction = wallet.getTransactions().get(1);
        assertEquals("Продукты", expenseTransaction.getCategory());
        assertEquals(new BigDecimal("25.00"), expenseTransaction.getAmount());
        assertEquals(TransactionType.EXPENSE, expenseTransaction.getType());
        assertEquals(date, expenseTransaction.getCreatedAt());
        assertEquals(new BigDecimal("25.00"), wallet.getBalance());
        assertEquals(new BigDecimal("50.00"), wallet.getTotalIncome());
        assertEquals(new BigDecimal("25.00"), wallet.getTotalExpenses());
        assertEquals(new BigDecimal("75.00"), wallet.getRemainingBudget(" ПРОДУКТЫ "));
        assertFalse(wallet.getBudgets().containsKey("Еда"));
        assertSame(renamed, wallet.getBudgets().get("Продукты").getCategory());
        assertEquals(new BigDecimal("100.00"), wallet.getBudgets().get("Продукты").getLimit());

        assertThrows(IllegalArgumentException.class,
                () -> wallet.updateCategory(renamed, " транспорт ", TransactionType.EXPENSE));
        assertThrows(IllegalArgumentException.class,
                () -> wallet.updateCategory(renamed, " ", TransactionType.EXPENSE));
        assertThrows(IllegalArgumentException.class,
                () -> wallet.updateCategory(renamed, "Продукты", null));
        assertThrows(IllegalArgumentException.class,
                () -> wallet.updateCategory(expense, "Устаревшая категория", TransactionType.EXPENSE));
        assertThrows(IllegalStateException.class,
                () -> wallet.updateCategory(renamed, "Другие доходы", TransactionType.INCOME));
        assertSame(renamed, wallet.findCategory("Продукты", TransactionType.EXPENSE));
        assertSame(expenseTransaction, wallet.getTransactions().get(1));
        assertEquals(new BigDecimal("75.00"), wallet.getRemainingBudget("Продукты"));
    }

}
