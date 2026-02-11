# Project Coding Standards & Style Guide

## 1. Naming Conventions

### Variables & Functions
- Java: camelCase
- C (and others such as Python, SQL): snake_case
- Follow the standard conventions of the language being used.
- Use descriptive names. Avoid single-letter variables (except simple loop counters).

### Classes
- Use PascalCase (e.g., UserController, GameEngine).

## 2. Commenting & Documentation

- Docstrings are required only for complex logic.
- Do not over-comment simple or self-explanatory code.
- Use comments for:
  - Non-obvious logic
  - Edge cases
  - Important design decisions
- Avoid redundant comments that restate obvious behavior.

## 3. Commit Message Style

- Use short, imperative tense commit messages.
  - Examples:
    - Add login validation
    - Fix null pointer exception
    - Update database schema

## 4. Branch Naming

- Use the format: feature/xyz
- Examples:
  - feature/user-auth
  - feature/game-logic
  - feature/ui-update

## 5. General Code Style

- Prioritize readability over cleverness.
- Keep functions small and focused.
- Maintain consistent formatting.
- Follow standard library conventions
