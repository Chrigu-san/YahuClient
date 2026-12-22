// SPDX-License-Identifier: GPL-3.0-only
/*
 *  Yahu Client
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, version 3.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

#pragma once

#include <QWidget>

class QAction;
class QLabel;
class QLineEdit;
class QMenu;
class QPushButton;

// The line above the instances: how many there are, a search field, the order they are shown in, and "New instance".
class YahuLibraryBar : public QWidget {
    Q_OBJECT
   public:
    explicit YahuLibraryBar(QAction* createAction, QWidget* parent = nullptr);

    void setCount(int shown, int total);
    void focusSearch();
    void clearSearch();

   signals:
    void searchChanged(const QString& text);
    void sortChanged();
    // Enter or the arrow key down in the search field: go to the first result
    void searchDone();

   protected:
    bool eventFilter(QObject* watched, QEvent* event) override;

   private:
    void updateSortLabel();

    QLabel* m_count = nullptr;
    QLineEdit* m_search = nullptr;
    QPushButton* m_sort = nullptr;
    QMenu* m_sortMenu = nullptr;
};
