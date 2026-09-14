-- =============================================================================
-- Expense Tracker - Complete Database Schema & Seed Script
-- =============================================================================

CREATE DATABASE IF NOT EXISTS expense_tracker;
USE expense_tracker;

-- -----------------------------------------------------------------------------
-- 1. USERS TABLE
-- Stores user accounts, authentication credentials, and profile info
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    username VARCHAR(50),
    email VARCHAR(100) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    mobile VARCHAR(15),
    currency VARCHAR(10) DEFAULT 'INR',
    currency_symbol VARCHAR(10) DEFAULT '₹',
    profile_pic MEDIUMTEXT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- -----------------------------------------------------------------------------
-- 2. FINANCIAL YEAR TABLE
-- Stores fiscal year records associated with each registered user
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS financial_year (
    fy_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    fy_name VARCHAR(50) NOT NULL,
    from_date TIMESTAMP NOT NULL,
    to_date TIMESTAMP NOT NULL,
    is_active TINYINT(1) DEFAULT 1,
    total_income DECIMAL(12, 2) DEFAULT 0.00,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fy_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- 3. CATEGORY TABLE
-- Categorization for both Expense (Debit) and Income (Credit) entries
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS category (
    category_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    category_name VARCHAR(100) NOT NULL,
    category_desc VARCHAR(200),
    category_type ENUM('Income', 'Expense') DEFAULT 'Expense',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_user_category UNIQUE (user_id, category_name, category_type),
    CONSTRAINT fk_category_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- 4. EXPENSE TRANSACTION TABLE
-- Records individual financial transactions (Debit/Credit) linked to category & fiscal year
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS expensetransaction (
    trans_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    fy_id INT NOT NULL,
    cat_id INT NOT NULL,
    transaction_type ENUM('Credit', 'Debit') NOT NULL,
    amount DECIMAL(10, 2) NOT NULL,
    remark VARCHAR(255),
    trans_date DATE NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_trans_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
    CONSTRAINT fk_trans_fy FOREIGN KEY (fy_id) REFERENCES financial_year(fy_id) ON DELETE CASCADE,
    CONSTRAINT fk_trans_cat FOREIGN KEY (cat_id) REFERENCES category(category_id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- 5. MONTHLY BUDGET TABLE
-- Stores monthly budget target per user & fiscal year / month
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS budget (
    budget_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    fy_id INT NOT NULL,
    month INT DEFAULT 0,
    amount DECIMAL(12, 2) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_budget_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
    CONSTRAINT fk_budget_fy FOREIGN KEY (fy_id) REFERENCES financial_year(fy_id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- 6. CATEGORY BUDGET TABLE
-- Stores monthly spending caps per category
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS category_budget (
    cat_budget_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    fy_id INT NOT NULL,
    cat_id INT NOT NULL,
    month INT DEFAULT 0,
    amount DECIMAL(12, 2) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_catbudget_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
    CONSTRAINT fk_catbudget_fy FOREIGN KEY (fy_id) REFERENCES financial_year(fy_id) ON DELETE CASCADE,
    CONSTRAINT fk_catbudget_cat FOREIGN KEY (cat_id) REFERENCES category(category_id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- SAMPLE SEED DATA
-- Default categories for new setups
-- -----------------------------------------------------------------------------
INSERT IGNORE INTO users (user_id, full_name, username, email, password, mobile)
VALUES (1, 'Heli Patel', 'heli', 'heli@example.com', 'Heli@1234', '+1 555 123 4567');

INSERT IGNORE INTO category (category_id, user_id, category_name, category_desc, category_type)
VALUES 
    (1, 1, 'Food & Dining', 'Groceries, restaurants, and food deliveries', 'Expense'),
    (2, 1, 'Transportation', 'Fuel, public transit, and ridesharing', 'Expense'),
    (3, 1, 'Housing & Utilities', 'Rent, electric, water, and internet bills', 'Expense'),
    (4, 1, 'Entertainment', 'Movies, games, subscriptions, and events', 'Expense'),
    (5, 1, 'Primary Salary', 'Monthly regular employment income', 'Income'),
    (6, 1, 'Investments', 'Dividends, capital gains, and interest', 'Income');

SHOW TABLES;
