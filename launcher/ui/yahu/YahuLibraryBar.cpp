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

#include "YahuLibraryBar.h"

#include <QAction>
#include <QActionGroup>
#include <QHBoxLayout>
#include <QKeyEvent>
#include <QLabel>
#include <QLineEdit>
#include <QMenu>
#include <QPushButton>
#include <QShortcut>

#include "Application.h"
#include "settings/SettingsObject.h"
#include "YahuStyle.h"

using namespace YahuStyle;

YahuLibraryBar::YahuLibraryBar(QAction* createAction, QWidget* parent) : QWidget(parent)
{
    setObjectName(QStringLiteral("yahuLibraryBar"));
    setAttribute(Qt::WA_TranslucentBackground, true);
    auto* row = new QHBoxLayout(this);
    row->setContentsMargins(30, 10, 28, 6);
    row->setSpacing(10);

    auto* title = new QLabel(tr("Library"), this);
    title->setFont(displayFont(15, QFont::Bold));
    row->addWidget(title);
    m_count = new QLabel(this);
    m_count->setProperty("yahuHint", true);
    row->addWidget(m_count);
    row->addStretch(1);

    m_search = new QLineEdit(this);
    m_search->setObjectName(QStringLiteral("yahuSearch"));
    m_search->setPlaceholderText(tr("Search"));
    m_search->setToolTip(tr("Name, group, version or mod loader (Ctrl+F)"));
    m_search->setClearButtonEnabled(true);
    m_search->addAction(QIcon::fromTheme(QStringLiteral("yahu-search")), QLineEdit::LeadingPosition);
    m_search->setFixedWidth(230);
    m_search->installEventFilter(this);
    connect(m_search, &QLineEdit::textChanged, this, &YahuLibraryBar::searchChanged);
    connect(m_search, &QLineEdit::returnPressed, this, &YahuLibraryBar::searchDone);
    row->addWidget(m_search);

    m_sort = new QPushButton(this);
    m_sort->setObjectName(QStringLiteral("yahuPill"));
    m_sort->setCursor(Qt::PointingHandCursor);
    m_sort->setToolTip(tr("Order of the instances"));
    m_sort->setIcon(QIcon::fromTheme(QStringLiteral("yahu-sort")));
    m_sortMenu = new QMenu(this);
    auto* group = new QActionGroup(this);
    const QList<std::pair<QString, QString>> modes = { { QStringLiteral("LastLaunch"), tr("Last played") },
                                                       { QStringLiteral("Playtime"), tr("Most played") },
                                                       { QStringLiteral("Name"), tr("Name") } };
    for (const auto& [id, label] : modes) {
        auto* action = m_sortMenu->addAction(label);
        action->setCheckable(true);
        action->setData(id);
        group->addAction(action);
        connect(action, &QAction::triggered, this, [this, id = id] {
            APPLICATION->settings()->set("InstSortMode", id);
            updateSortLabel();
            emit sortChanged();
        });
    }
    connect(m_sort, &QPushButton::clicked, this, [this] {
        updateSortLabel();
        m_sortMenu->popup(m_sort->mapToGlobal(QPoint(0, m_sort->height() + 6)));
    });
    row->addWidget(m_sort);

    auto* create = new QPushButton(tr("New instance"), this);
    create->setObjectName(QStringLiteral("yahuPill"));
    create->setIcon(QIcon::fromTheme(QStringLiteral("new")));
    create->setCursor(Qt::PointingHandCursor);
    connect(create, &QPushButton::clicked, createAction, &QAction::trigger);
    row->addWidget(create);

    auto* find = new QShortcut(QKeySequence::Find, this);
    connect(find, &QShortcut::activated, this, &YahuLibraryBar::focusSearch);
    updateSortLabel();
}

void YahuLibraryBar::updateSortLabel()
{
    const QString mode = APPLICATION->settings()->get("InstSortMode").toString();
    for (auto* action : m_sortMenu->actions()) {
        if (action->data().toString() == mode) {
            action->setChecked(true);
            m_sort->setText(action->text());
        }
    }
}

void YahuLibraryBar::setCount(int shown, int total)
{
    m_count->setText(shown == total ? QString::number(total) : tr("%1 of %2").arg(shown).arg(total));
    m_search->setVisible(total > 0);
    m_sort->setVisible(total > 1);
    updateSortLabel();
}

void YahuLibraryBar::focusSearch()
{
    m_search->setFocus();
    m_search->selectAll();
}

void YahuLibraryBar::clearSearch()
{
    m_search->clear();
}

bool YahuLibraryBar::eventFilter(QObject* watched, QEvent* event)
{
    if (watched == m_search && event->type() == QEvent::KeyPress) {
        const int key = static_cast<QKeyEvent*>(event)->key();
        if (key == Qt::Key_Escape && !m_search->text().isEmpty()) {
            m_search->clear();
            return true;
        }
        if (key == Qt::Key_Down) {
            emit searchDone();
            return true;
        }
    }
    return QWidget::eventFilter(watched, event);
}
