package com.personalfinance.model;

import java.math.BigDecimal;
import java.util.*;

import static java.math.BigDecimal.ZERO;

public class Wallet {
    private BigDecimal balance;
    private final List<Transaction> transactions;
    private final Map<String, Budget> budgets;
    private final List<Category> categories;

    public Wallet() {
        transactions = new ArrayList<>();
        balance = ZERO;
        budgets = new HashMap<>();
        categories = new ArrayList<>();
    }


    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }

    public BigDecimal getBalance() {
        return balance;
    }

    private void deposit(BigDecimal amount) {

        if ((amount == null)) {
            throw new IllegalArgumentException(
                    "Сумма пополнения не может быть null"
            );
        }

        if (amount.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Сумма пополнения должна быть больше нуля"
            );
        }

        balance = balance.add(amount);
    }

    private void withdraw(BigDecimal amount) {

        if ((amount == null)) {
            throw new IllegalArgumentException(
                    "Сумма списания не может быть null"
            );
        }

        if (amount.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Сумма списания должна быть больше нуля"
            );
        }
        balance = balance.subtract(amount);

    }

    public void addTransaction(Transaction transaction) {
        if (transaction == null) {
            throw new IllegalArgumentException(
                    "Операция не может быть null"
            );
        }
        if (transaction.getType() == TransactionType.INCOME) {
            deposit(transaction.getAmount());

        } else if (transaction.getType() == TransactionType.EXPENSE) {
            withdraw(transaction.getAmount());
        } else {
            throw new IllegalArgumentException(
                    "Операция типа: " + transaction.getType() + " не поддерживается"
            );
        }
        transactions.add(transaction);

    }

    public void addBudget(Budget budget) {
        if (budget == null) {
            throw new IllegalArgumentException(
                    "Бюджет не может быть null"
            );
        }
        String categoryName = budget.getCategory().getName();

        if (findCategory(categoryName, TransactionType.EXPENSE) == null) {
            throw new IllegalArgumentException(
                    "Категория расходов '" + categoryName + "' не найдена в кошельке");
        }

        if (findBudget(categoryName) != null) {
            throw new IllegalArgumentException("Бюджет для категории " + categoryName + " уже существует");
        }

        budgets.put(categoryName, budget);

    }

    public BigDecimal getTotalIncome() {
        BigDecimal sum = ZERO;

        for (Transaction transaction : transactions) {
            if (transaction.getType() == TransactionType.INCOME) {
                sum = sum.add(transaction.getAmount());
            }
        }

        return sum;
    }

    public BigDecimal getTotalExpenses() {
        BigDecimal sum = ZERO;

        for (Transaction transaction : transactions) {
            if (transaction.getType() == TransactionType.EXPENSE) {
                sum = sum.add(transaction.getAmount());
            }
        }

        return sum;
    }


    public Map<String, Budget> getBudgets() {
        return Collections.unmodifiableMap(budgets);
    }

    public BigDecimal getExpensesByCategory(String categoryName) {
        if (categoryName == null || categoryName.isBlank()) {
            throw new IllegalArgumentException(
                    "Имя категории не может быть null"
            );
        }

        String normalizedName = Category.normalizeName(categoryName);
        BigDecimal sum = ZERO;


        for (Transaction transaction : transactions) {
            if (transaction.getType() == TransactionType.EXPENSE
                    && Category.normalizeName(transaction.getCategory()).equals(normalizedName)) {

                sum = sum.add(transaction.getAmount());
            }
        }

        return sum;

    }

    public BigDecimal getRemainingBudget(String categoryName) {

        if (categoryName == null || categoryName.isBlank()) {
            throw new IllegalArgumentException(
                    "Название категории не может быть пустым"
            );
        }

        Budget budgetsForCategory = findBudget(categoryName);

        if (budgetsForCategory == null) {
            throw new IllegalArgumentException(
                    "Бюджет для категории '" + categoryName + "' не найден"
            );
        }

        BigDecimal categoryLimit = budgetsForCategory.getLimit();
        BigDecimal expensesForCategory = getExpensesByCategory(categoryName);

        return categoryLimit.subtract(expensesForCategory);

    }

    public boolean isBudgetExceeded(String categoryName) {
        return getRemainingBudget(categoryName).compareTo(ZERO) < 0;
    }

    private Budget findBudget(String categoryName) {
        String normalizedName = Category.normalizeName(categoryName);
        for (Budget budget : budgets.values()) {
            if (Category.normalizeName(budget.getCategory().getName()).equals(normalizedName)) {
                return budget;
            }
        }
        return null;
    }


    public List<Category> getCategories() {
        return Collections.unmodifiableList(categories);
    }

    public void addCategory(Category category) {
        if (category == null) {
            throw new IllegalArgumentException(
                    "Категория не может быть null"
            );
        }

        if (findCategory(category.getName(), category.getType()) != null) {
            throw new IllegalArgumentException("Категория '" + category.getName() + "' уже существует");
        }
        categories.add(category);
    }

    public Category findCategory(String name, TransactionType type) {
        String normalizedName = Category.normalizeName(name);
        if (type == null) {
            throw new IllegalArgumentException("Тип категории не может быть null");
        }
        for (Category category : categories) {
            if (category.getType() == type
                    && Category.normalizeName(category.getName()).equals(normalizedName)) {
                return category;
            }
        }
        return null;
    }

    public void removeCategory(Category category) {
        if (!categories.contains(category)) {
            throw new IllegalArgumentException("Категория не найдена");
        }
        validateCategoryUnused(category);
        categories.remove(category);
    }

    public Category updateCategory(Category category, String newName, TransactionType newType) {
        int index = categories.indexOf(category);
        if (index < 0) {
            throw new IllegalArgumentException("Категория не найдена");
        }

        Category updated = new Category(newType, newName);
        Category duplicate = findCategory(updated.getName(), newType);
        if (duplicate != null && duplicate != category) {
            throw new IllegalArgumentException("Категория '" + updated.getName() + "' уже существует");
        }
        if (newType != category.getType()) {
            validateCategoryUnused(category);
        }

        String oldName = Category.normalizeName(category.getName());
        Budget budget = category.getType() == TransactionType.EXPENSE
                ? findBudget(category.getName())
                : null;

        // Меняется только название категории; суммы, типы и даты операций сохраняются.
        for (int i = 0; i < transactions.size(); i++) {
            Transaction transaction = transactions.get(i);
            if (transaction.getType() == category.getType()
                    && Category.normalizeName(transaction.getCategory()).equals(oldName)) {
                transactions.set(i, new Transaction(transaction.getAmount(), transaction.getType(),
                        updated.getName(), transaction.getCreatedAt()));
            }
        }
        categories.set(index, updated);
        if (budget != null) {
            budgets.remove(budget.getCategory().getName());
            budgets.put(updated.getName(), new Budget(updated, budget.getLimit()));
        }
        return updated;
    }

    private void validateCategoryUnused(Category category) {
        String name = Category.normalizeName(category.getName());
        for (Transaction transaction : transactions) {
            if (transaction.getType() == category.getType()
                    && Category.normalizeName(transaction.getCategory()).equals(name)) {
                throw new IllegalStateException("Категория используется в операциях");
            }
        }
        if (category.getType() == TransactionType.EXPENSE && findBudget(category.getName()) != null) {
            throw new IllegalStateException("Для категории установлен бюджет");
        }
    }

}
