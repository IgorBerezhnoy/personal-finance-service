package com.personalfinance.cli;

import com.personalfinance.model.*;
import com.personalfinance.persistence.JsonFileStorage;
import com.personalfinance.service.AuthService;
import com.personalfinance.service.CategoryService;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class ConsoleApp {
    private final Scanner scanner;
    private final AuthService authService;
    private final JsonFileStorage storage;
    private final CategoryService categoryService;
    private boolean isRunning;

    public ConsoleApp(AuthService authService, JsonFileStorage storage) {
        this.scanner = new Scanner(System.in);
        this.authService = authService;
        this.storage = storage;
        this.categoryService = new CategoryService();
        isRunning = true;
    }

    public void run() throws IOException {
        authService.load(storage);

        System.out.println("Добро пожаловать в Personal Finance Service!");
        System.out.println("Введите 'help' для списка команд.");

        while (isRunning) {
            System.out.print("> ");

            if (!scanner.hasNextLine()) {
                break;
            }

            String command = scanner.nextLine().trim();
            try {
                handleCommand(command);
            } catch (NoSuchElementException e) {
                isRunning = false;
            }
        }

        authService.save(storage);
        System.out.println("Данные сохранены. До свидания!");
    }

    private void handleCommand(String command) {
        switch (command) {
            case "help" -> printHelp();
            case "register" -> handleRegister();
            case "login" -> handleLogin();
            case "logout" -> handleLogout();
            case "balance" -> handleShowBalance();
            case "income" -> handleAddTransaction(TransactionType.INCOME);
            case "expense" -> handleAddTransaction(TransactionType.EXPENSE);
            case "transactions" -> handleShowTransactions();
            case "category-add" -> handleAddCategory();
            case "category-list" -> handleListCategories();
            case "category-edit" -> handleEditCategory();
            case "category-remove" -> handleRemoveCategory();
            case "budget-set" -> handleSetBudget();
            case "budget-list" -> handleListBudgets();
            case "stats" -> handleShowStatistics();
            case "budget-status" -> handleBudgetStatus();
            case "filter" -> handleFilterTransactions();

            case "exit" -> {
                System.out.println("Завершение программы...");
                isRunning = false;
            }

            case "" -> {
                // Пустую команду игнорируем.
            }

            default -> System.out.println("Неизвестная команда: " + command);
        }
    }

    private void handleRegister() {
        System.out.println("Введите ваши данные для регистрации:");
        System.out.println("Введите имя пользователя:");
        String username = scanner.nextLine().trim();

        System.out.println("Введите пароль:");
        String password = scanner.nextLine();

        try {
            authService.register(username, password);
            System.out.println("Регистрация прошла успешно.");
        } catch (IllegalArgumentException e) {
            System.out.println("Ошибка регистрации: " + e.getMessage());
        }
    }

    private void handleLogin() {
        System.out.println("Введите имя пользователя:");
        String username = scanner.nextLine().trim();

        System.out.println("Введите пароль:");
        String password = scanner.nextLine();

        try {
            authService.login(username, password);
            System.out.println("Вы успешно вошли в учётную запись.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Ошибка входа: " + e.getMessage());
        }
    }

    private void handleLogout() {
        if (authService.getCurrentUser() == null) {
            System.out.println("Вы не авторизованы.");
            return;
        }

        authService.logout();
        System.out.println("Вы успешно вышли из учётной записи.");
    }

    private void handleShowBalance() {
        User user = authService.getCurrentUser();
        if (user == null) {
            System.out.println("Сначала войдите в учётную запись");
            return;
        }

        System.out.println("Текущий баланс: " + user.getWallet().getBalance().toPlainString());
    }

    private void handleAddTransaction(TransactionType type) {
        User user = authService.getCurrentUser();

        if (user == null) {
            System.out.println("Сначала войдите в учётную запись.");
            return;
        }

        String operation = type == TransactionType.INCOME ? "дохода" : "расхода";
        System.out.println("Добавление " + operation);

        System.out.print("Введите сумму: ");
        String amountInput = scanner.nextLine().trim();

        BigDecimal amount;

        try {
            amount = new BigDecimal(amountInput);
        } catch (NumberFormatException e) {
            System.out.println("Ошибка: сумма должна быть числом.");
            return;
        }

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            System.out.println("Ошибка: сумма должна быть больше нуля.");
            return;
        }

        System.out.print("Введите категорию: ");
        String categoryName = scanner.nextLine().trim();

        if (categoryName.isBlank()) {
            System.out.println("Ошибка: категория не может быть пустой.");
            return;
        }

        Wallet wallet = user.getWallet();

        Category selectedCategory = null;

        for (Category category : wallet.getCategories()) {
            if (category.getType() == type
                    && Category.normalizeName(category.getName())
                            .equals(Category.normalizeName(categoryName))) {
                selectedCategory = category;
                break;
            }
        }

        if (selectedCategory == null) {
            System.out.println("Ошибка: такой категории нет. Сначала создайте категорию.");
            return;
        }

        categoryName = selectedCategory.getName();

        try {
            Transaction transaction = new Transaction(amount, type, categoryName);
            wallet.addTransaction(transaction);

            System.out.println("Операция успешно добавлена!");
            System.out.println("Текущий баланс: " + wallet.getBalance());

            if (type == TransactionType.EXPENSE) {
                Budget selectedBudget = null;

                for (Budget budget : wallet.getBudgets().values()) {
                    if (Category.normalizeName(budget.getCategory().getName())
                            .equals(Category.normalizeName(categoryName))) {
                        selectedBudget = budget;
                        break;
                    }
                }

                if (selectedBudget != null) {
                    BigDecimal limit = selectedBudget.getLimit();
                    BigDecimal spent = wallet.getExpensesByCategory(categoryName);

                    if (spent.compareTo(limit) > 0) {
                        System.out.println(
                                "Внимание: превышен бюджет категории " + categoryName);
                    } else if (limit.compareTo(BigDecimal.ZERO) > 0
                            && spent.compareTo(
                                    limit.multiply(new BigDecimal("0.8"))) >= 0) {
                        System.out.println(
                                "Предупреждение: использовано 80% или больше бюджета категории "
                                        + categoryName);
                    }
                }
            }

        } catch (IllegalArgumentException e) {
            System.out.println("Ошибка: " + e.getMessage());
        }
    }

    private void handleShowTransactions() {
        User user = authService.getCurrentUser();

        if (user == null) {
            System.out.println("Сначала войдите в учётную запись.");
            return;
        }

        List<Transaction> transactions = user.getWallet().getTransactions();

        if (transactions.isEmpty()) {
            System.out.println("История операций пока пуста.");
            return;
        }

        System.out.println("История операций:");

        for (int i = 0; i < transactions.size(); i++) {
            Transaction transaction = transactions.get(i);

            String type = transaction.getType() == TransactionType.INCOME
                    ? "Доход"
                    : "Расход";

            System.out.printf(
                    "%d. %s | %s | %s | %s%n",
                    i + 1,
                    type,
                    transaction.getAmount(),
                    transaction.getCategory(),
                    transaction.getCreatedAt().format(
                            java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")));
        }
    }

    private void handleAddCategory() {
        User user = authService.getCurrentUser();

        if (user == null) {
            System.out.println("Сначала войдите в учётную запись.");
            return;
        }

        System.out.print("Название категории: ");
        String name = scanner.nextLine().trim();

        TransactionType type = readCategoryType("Тип категории (доходы/расходы): ");
        if (type == null) {
            return;
        }

        try {
            Category category = new Category(type, name);
            categoryService.addCategory(user.getWallet(), category);

            System.out.println("Категория успешно добавлена!");
        } catch (IllegalArgumentException e) {
            System.out.println("Ошибка: " + e.getMessage());
        }
    }

    private void handleListCategories() {
        User user = authService.getCurrentUser();

        if (user == null) {
            System.out.println("Сначала войдите в учётную запись.");
            return;
        }

        var categories = user.getWallet().getCategories();

        if (categories.isEmpty()) {
            System.out.println("Категорий пока нет.");
            return;
        }

        System.out.println("Ваши категории:");

        for (Category category : categories) {
            String type = category.getType() == TransactionType.INCOME
                    ? "Доход"
                    : "Расход";

            System.out.println("- " + category.getName() + " (" + type + ")");
        }
    }

    private void handleEditCategory() {
        User user = authService.getCurrentUser();
        if (user == null) {
            System.out.println("Сначала войдите в учётную запись.");
            return;
        }

        System.out.print("Текущее название категории: ");
        String name = scanner.nextLine().strip();
        TransactionType type = readCategoryType("Текущий тип (доходы/расходы): ");
        if (type == null) {
            return;
        }

        try {
            Wallet wallet = user.getWallet();
            if (categoryService.findCategory(wallet, name, type) == null) {
                System.out.println("Ошибка: категория не найдена.");
                return;
            }
            System.out.print("Новое название категории: ");
            String newName = scanner.nextLine().strip();
            TransactionType newType = readCategoryType("Новый тип (доходы/расходы): ");
            if (newType == null) {
                return;
            }

            categoryService.updateCategory(wallet, name, type, newName, newType);
            System.out.println("Категория успешно изменена!");
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Ошибка: " + e.getMessage());
        }
    }

    private void handleRemoveCategory() {
        User user = authService.getCurrentUser();
        if (user == null) {
            System.out.println("Сначала войдите в учётную запись.");
            return;
        }

        System.out.print("Название категории: ");
        String name = scanner.nextLine().strip();
        TransactionType type = readCategoryType("Тип категории (доходы/расходы): ");
        if (type == null) {
            return;
        }

        try {
            categoryService.removeCategory(user.getWallet(), name, type);
            System.out.println("Категория успешно удалена!");
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Ошибка: " + e.getMessage());
        }
    }

    private TransactionType readCategoryType(String prompt) {
        System.out.print(prompt);
        String input = scanner.nextLine().strip().toLowerCase(Locale.ROOT);
        switch (input) {
            case "доходы" -> {
                return TransactionType.INCOME;
            }
            case "расходы" -> {
                return TransactionType.EXPENSE;
            }
            default -> {
                System.out.println("Ошибка: укажите 'доходы' или 'расходы'.");
                return null;
            }
        }
    }

    private void handleSetBudget() {
        User user = authService.getCurrentUser();

        if (user == null) {
            System.out.println("Сначала войдите в учётную запись.");
            return;
        }

        Wallet wallet = user.getWallet();

        System.out.print("Название категории расходов: ");
        String name = scanner.nextLine().trim();

        Category category = name.isBlank()
                ? null
                : wallet.findCategory(name, TransactionType.EXPENSE);

        if (category == null) {
            System.out.println("Ошибка: категория расходов не найдена.");
            return;
        }

        System.out.print("Введите лимит бюджета: ");

        BigDecimal limit;

        try {
            limit = new BigDecimal(scanner.nextLine().trim());
        } catch (NumberFormatException e) {
            System.out.println("Ошибка: лимит должен быть числом.");
            return;
        }

        if (limit.compareTo(BigDecimal.ZERO) < 0) {
            System.out.println("Ошибка: лимит не может быть отрицательным.");
            return;
        }

        try {
            Budget existingBudget = null;

            for (Budget budget : wallet.getBudgets().values()) {
                if (Category.normalizeName(budget.getCategory().getName())
                        .equals(Category.normalizeName(category.getName()))) {
                    existingBudget = budget;
                    break;
                }
            }

            if (existingBudget == null) {
                wallet.addBudget(new Budget(category, limit));
                System.out.println("Бюджет успешно создан!");
            } else {
                existingBudget.setLimit(limit);
                System.out.println("Лимит бюджета успешно изменён!");
            }
        } catch (IllegalArgumentException e) {
            System.out.println("Ошибка: " + e.getMessage());
        }
    }

    private void handleListBudgets() {
        User user = authService.getCurrentUser();

        if (user == null) {
            System.out.println("Сначала войдите в учётную запись.");
            return;
        }

        Wallet wallet = user.getWallet();

        if (wallet.getBudgets().isEmpty()) {
            System.out.println("Бюджеты пока не установлены.");
            return;
        }

        System.out.println("Ваши бюджеты:");

        for (Budget budget : wallet.getBudgets().values()) {
            String name = budget.getCategory().getName();

            BigDecimal spent = wallet.getExpensesByCategory(name);
            BigDecimal remaining = budget.getLimit().subtract(spent);

            System.out.println("-------------------------");
            System.out.println("Категория: " + name);
            System.out.println("Лимит: " + budget.getLimit());
            System.out.println("Потрачено: " + spent);
            System.out.println("Осталось: " + remaining);

            if (remaining.compareTo(BigDecimal.ZERO) < 0) {
                System.out.println("ВНИМАНИЕ: бюджет превышен!");
            }
        }
    }

    private void handleShowStatistics() {
        User user = authService.getCurrentUser();

        if (user == null) {
            System.out.println("Сначала войдите в учётную запись.");
            return;
        }

        Wallet wallet = user.getWallet();

        System.out.println("=== Финансовая статистика ===");
        System.out.println("Общий доход: " + wallet.getTotalIncome());
        System.out.println("Общий расход: " + wallet.getTotalExpenses());
        System.out.println("Текущий баланс: " + wallet.getBalance());

        System.out.println("\nРасходы по категориям:");

        boolean hasExpenses = false;

        for (Category category : wallet.getCategories()) {
            if (category.getType() != TransactionType.EXPENSE) {
                continue;
            }

            BigDecimal spent = wallet.getExpensesByCategory(category.getName());

            if (spent.compareTo(BigDecimal.ZERO) > 0) {
                System.out.println(category.getName() + ": " + spent);
                hasExpenses = true;
            }
        }

        if (!hasExpenses) {
            System.out.println("Расходов пока нет.");
        }
    }

    private void handleBudgetStatus() {
        User user = authService.getCurrentUser();

        if (user == null) {
            System.out.println("Сначала войдите в учётную запись.");
            return;
        }

        Wallet wallet = user.getWallet();

        if (wallet.getBudgets().isEmpty()) {
            System.out.println("У вас пока нет установленных бюджетов.");
            return;
        }

        System.out.println("=== Состояние бюджетов ===");

        for (Budget budget : wallet.getBudgets().values()) {
            String categoryName = budget.getCategory().getName();
            BigDecimal limit = budget.getLimit();
            BigDecimal spent = wallet.getExpensesByCategory(categoryName);
            BigDecimal remaining = limit.subtract(spent);

            System.out.println("\nКатегория: " + categoryName);
            System.out.println("Лимит: " + limit);
            System.out.println("Потрачено: " + spent);
            System.out.println("Осталось: " + remaining);

            if (spent.compareTo(limit) > 0) {
                System.out.println("ВНИМАНИЕ: бюджет превышен!");
            } else if (limit.compareTo(BigDecimal.ZERO) > 0
                    && spent.compareTo(limit.multiply(new BigDecimal("0.8"))) >= 0) {
                System.out.println("Предупреждение: использовано 80% или больше бюджета.");
            }
        }
    }

    private void handleFilterTransactions() {
        User user = authService.getCurrentUser();

        if (user == null) {
            System.out.println("Сначала войдите в учётную запись.");
            return;
        }

        System.out.print("Введите категории через запятую: ");
        String input = scanner.nextLine();

        Set<String> selectedCategories = new HashSet<>();

        for (String name : input.split(",")) {
            if (!name.isBlank()) {
                selectedCategories.add(Category.normalizeName(name));
            }
        }

        if (selectedCategories.isEmpty()) {
            System.out.println("Ошибка: укажите хотя бы одну категорию.");
            return;
        }

        List<Transaction> filtered = new ArrayList<>();
        BigDecimal totalIncome = BigDecimal.ZERO;
        BigDecimal totalExpenses = BigDecimal.ZERO;

        for (Transaction transaction : user.getWallet().getTransactions()) {
            String categoryName = Category.normalizeName(transaction.getCategory());

            if (!selectedCategories.contains(categoryName)) {
                continue;
            }

            filtered.add(transaction);

            if (transaction.getType() == TransactionType.INCOME) {
                totalIncome = totalIncome.add(transaction.getAmount());
            } else if (transaction.getType() == TransactionType.EXPENSE) {
                totalExpenses = totalExpenses.add(transaction.getAmount());
            }
        }

        if (filtered.isEmpty()) {
            System.out.println("Операций по выбранным категориям не найдено.");
            return;
        }

        System.out.println("=== Операции по выбранным категориям ===");

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

        for (int i = 0; i < filtered.size(); i++) {
            Transaction transaction = filtered.get(i);

            String type = transaction.getType() == TransactionType.INCOME
                    ? "Доход"
                    : "Расход";

            System.out.printf(
                    "%d. %s | %s | %s | %s%n",
                    i + 1,
                    type,
                    transaction.getAmount(),
                    transaction.getCategory(),
                    transaction.getCreatedAt().format(formatter));
        }

        System.out.println("Всего доходов: " + totalIncome);
        System.out.println("Всего расходов: " + totalExpenses);
    }

    private static void printHelp() {
        System.out.println("""
                Доступные команды:
                  help          - Показать список команд
                  register      - Зарегистрировать пользователя
                  login         - Войти в учётную запись
                  logout        - Выйти из учётной записи
                  balance       - Посмотреть баланс кошелька

                  income        - Добавить доход
                  expense       - Добавить расход
                  transactions  - Посмотреть историю операций

                  category-add  - Создать категорию доходов или расходов
                  category-list - Показать список категорий
                  category-edit - Изменить название или тип категории
                  category-remove - Удалить неиспользуемую категорию

                  stats         - Показать доходы, расходы и финансовую статистику
                  budget-status - Проверить состояние бюджетов и предупреждения
                  filter        - Найти операции по одной или нескольким категориям

                  budget-set    - Установить или изменить лимит расходов
                  budget-list   - Показать бюджеты и оставшиеся средства
                  exit          - Сохранить данные и завершить программу
                """);
    }
}
