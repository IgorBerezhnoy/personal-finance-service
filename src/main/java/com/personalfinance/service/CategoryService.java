
package com.personalfinance.service;

import com.personalfinance.model.Category;
import com.personalfinance.model.TransactionType;
import com.personalfinance.model.Wallet;

import java.util.List;

public class CategoryService {

    public void addCategory(Wallet wallet, Category category) {
        validateWallet(wallet);

        wallet.addCategory(category);
    }

    public List<Category> getCategories(Wallet wallet) {
        validateWallet(wallet);
        return wallet.getCategories();
    }

    public Category findCategory(
            Wallet wallet,
            String name,
            TransactionType type
    ) {
        validateWallet(wallet);
        return wallet.findCategory(name, type);
    }

    public void removeCategory(
            Wallet wallet,
            String name,
            TransactionType type
    ) {
        validateWallet(wallet);
        Category category = findCategory(wallet, name, type);

        if (category == null) {
            throw new IllegalArgumentException(
                    "Категория '" + name + "' не найдена"
            );
        }

        wallet.removeCategory(category);
    }

    public Category updateCategory(Wallet wallet, String name, TransactionType type,
                                   String newName, TransactionType newType) {
        validateWallet(wallet);
        Category category = wallet.findCategory(name, type);
        if (category == null) {
            throw new IllegalArgumentException("Категория '" + name + "' не найдена");
        }
        return wallet.updateCategory(category, newName, newType);
    }

    private void validateWallet(Wallet wallet) {
        if (wallet == null) {
            throw new IllegalArgumentException(
                    "Кошелёк не может быть null"
            );
        }
    }

}
