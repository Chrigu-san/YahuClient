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

#include "YahuTheme.h"

#include <QObject>

#include "ui/yahu/YahuStyle.h"

using namespace YahuStyle;

QString YahuTheme::id()
{
    return "yahu";
}

QString YahuTheme::name()
{
    return QObject::tr("Yahu Black");
}

QString YahuTheme::tooltip()
{
    return QObject::tr("The Yahu Client look");
}

QPalette YahuTheme::colorScheme()
{
    QPalette p;
    p.setColor(QPalette::Window, ink);
    p.setColor(QPalette::WindowText, text);
    p.setColor(QPalette::Base, surface);
    p.setColor(QPalette::AlternateBase, raised);
    p.setColor(QPalette::ToolTipBase, raisedHi);
    p.setColor(QPalette::ToolTipText, text);
    p.setColor(QPalette::Text, text);
    p.setColor(QPalette::Button, raised);
    p.setColor(QPalette::ButtonText, text);
    p.setColor(QPalette::BrightText, gold);
    p.setColor(QPalette::Light, lineHi);
    p.setColor(QPalette::Midlight, line);
    p.setColor(QPalette::Mid, line);
    p.setColor(QPalette::Dark, ink);
    p.setColor(QPalette::Shadow, Qt::black);
    p.setColor(QPalette::Link, accentHi);
    p.setColor(QPalette::LinkVisited, accent);
    p.setColor(QPalette::Highlight, accent);
    p.setColor(QPalette::HighlightedText, ink);
    p.setColor(QPalette::PlaceholderText, faint);
    p.setColor(QPalette::Accent, accent);
    return fadeInactive(p, fadeAmount(), fadeColor());
}

double YahuTheme::fadeAmount()
{
    return 0.55;
}

QColor YahuTheme::fadeColor()
{
    return ink;
}

bool YahuTheme::hasStyleSheet()
{
    return true;
}

LogColors YahuTheme::logColorScheme()
{
    LogColors colors = defaultLogColors(colorScheme());
    colors.foreground[MessageLevel::Launcher] = accent;
    colors.foreground[MessageLevel::Debug] = muted;
    colors.foreground[MessageLevel::Warning] = gold;
    colors.foreground[MessageLevel::Error] = danger;
    colors.foreground[MessageLevel::Fatal] = danger;
    return colors;
}

QString YahuTheme::appStyleSheet()
{
    // Tokens are spliced in so the sheet stays in sync with YahuStyle.h.
    QString qss = QStringLiteral(R"QSS(
* { outline: 0; }

QMainWindow, QDialog, QWizard { background: @ink; }
QMainWindow[yahuOverlay="true"], QDialog[yahuOverlay="true"] { background: transparent; }
QMainWindow::separator { background: @line; width: 2px; height: 2px; }

/* Everything is a block: 2px edges, light on top, dark at the bottom, small square-ish corners. */

QToolTip {
    color: @text; background: @surface; border: 2px solid @amethyst;
    border-radius: 0px; padding: 6px 10px;
}

QToolBar { background: transparent; border: none; spacing: 4px; padding: 4px; }
QToolBar QToolButton { border-radius: 3px; padding: 6px; border: 2px solid transparent; color: @muted; }
QToolBar QToolButton:hover { background: @raised; border-color: @lineHi @line @edge @line; color: @text; }
QToolBar QToolButton:checked { background: @raisedHi; border-color: @accent; color: @text; }
QToolBar QToolButton:disabled { color: @faint; }
QToolBar::separator { background: @line; width: 2px; height: 2px; margin: 6px; }

QStatusBar { background: @ink; color: @faint; border-top: 2px solid @line; }
QStatusBar QLabel { color: @faint; padding: 0px 8px; }
QStatusBar::item { border: none; }

/* ---------- Menus ---------- */
QMenuBar { background: @ink; color: @muted; }
QMenuBar::item { padding: 6px 10px; background: transparent; border-radius: 3px; }
QMenuBar::item:selected { background: @raised; color: @text; }
QMenu {
    background: @surface; border: 2px solid @lineHi; border-bottom-color: @edge; border-right-color: @edge;
    border-radius: 3px; padding: 6px; color: @text;
}
QMenu::item { padding: 8px 28px 8px 12px; border-radius: 2px; border-left: 3px solid transparent; }
QMenu::item:selected { background: @raisedHi; color: @text; border-left-color: @accent; }
QMenu::item:disabled { color: @faint; background: transparent; }
QMenu::separator { height: 2px; background: @line; margin: 5px 8px; }
QMenu::icon { padding-left: 8px; }
QMenu::indicator { width: 14px; height: 14px; left: 6px; }
QMenu::right-arrow { image: url(:/yahu/chevron-right.svg); width: 12px; height: 12px; }

/* ---------- Buttons: a block that sinks in when pressed ---------- */
QPushButton {
    background: @raisedHi; color: @text; border: 2px solid @line;
    border-top-color: @lineHi; border-left-color: @lineHi; border-bottom: 4px solid @edge;
    border-radius: 3px; padding: 8px 18px; min-height: 18px; font-weight: 700;
}
QPushButton:hover { background: @lineHi; border-top-color: @muted; border-left-color: @muted; }
QPushButton:pressed { background: @raised; border-bottom-width: 2px; padding-top: 10px; }
QPushButton:disabled { color: @faint; background: @surface; border-color: @surface; border-bottom-color: @surface; }
QPushButton:default {
    background: @accent; color: @ink; border-color: @accentLo; border-top-color: @accentHi; border-left-color: @accentHi;
    border-bottom-color: @accentDeep; font-weight: 800;
}
QPushButton:default:hover { background: @accentHi; }
QPushButton:default:pressed { background: @accentLo; border-bottom-width: 2px; padding-top: 10px; }
QPushButton:default:disabled { background: @raised; color: @faint; border-color: @line; border-bottom-color: @line; }
QPushButton:checked { background: @raisedHi; border-color: @accent; }
QPushButton::menu-indicator { image: url(:/yahu/chevron-down.svg); subcontrol-origin: padding; subcontrol-position: center right; right: 8px; width: 10px; }

QToolButton { color: @text; border-radius: 3px; }
QToolButton:hover { background: @raised; }
QToolButton[popupMode="1"] { padding-right: 16px; }
QToolButton::menu-button { border: none; width: 14px; }
QToolButton::menu-arrow, QToolButton::menu-indicator { image: url(:/yahu/chevron-down.svg); width: 10px; height: 10px; }

QCommandLinkButton {
    background: @raised; border: 2px solid @line; border-top-color: @lineHi; border-bottom: 4px solid @edge;
    border-radius: 3px; color: @text; padding: 12px;
}
QCommandLinkButton:hover { border-color: @sky; background: @raisedHi; }

/* ---------- Inputs: sunk into the surface (dark on top, light at the bottom) ---------- */
QLineEdit, QSpinBox, QDoubleSpinBox, QDateTimeEdit, QKeySequenceEdit {
    background: @ink; color: @text; border: 2px solid @line; border-top-color: @edge; border-left-color: @edge;
    border-radius: 2px; padding: 7px 11px; selection-background-color: @accent; selection-color: @ink;
}
QLineEdit:hover, QSpinBox:hover, QDoubleSpinBox:hover { border-bottom-color: @lineHi; border-right-color: @lineHi; }
QLineEdit:focus, QSpinBox:focus, QDoubleSpinBox:focus, QComboBox:focus { border-color: @sky; }
QLineEdit:disabled, QSpinBox:disabled, QDoubleSpinBox:disabled { color: @faint; }
QSpinBox::up-button, QDoubleSpinBox::up-button, QSpinBox::down-button, QDoubleSpinBox::down-button {
    background: transparent; border: none; width: 18px;
}
QSpinBox::up-arrow, QDoubleSpinBox::up-arrow { image: url(:/yahu/chevron-up.svg); width: 10px; height: 10px; }
QSpinBox::down-arrow, QDoubleSpinBox::down-arrow { image: url(:/yahu/chevron-down.svg); width: 10px; height: 10px; }

QComboBox {
    background: @raisedHi; color: @text; border: 2px solid @line; border-top-color: @lineHi; border-left-color: @lineHi;
    border-bottom: 4px solid @edge; border-radius: 3px; padding: 6px 30px 6px 11px; min-height: 18px;
}
QComboBox:hover { background: @lineHi; }
QComboBox:disabled { color: @faint; }
QComboBox::drop-down { border: none; width: 26px; }
QComboBox::down-arrow { image: url(:/yahu/chevron-down.svg); width: 12px; height: 12px; }
QComboBox QAbstractItemView {
    background: @surface; border: 2px solid @lineHi; border-radius: 0px; padding: 4px;
    selection-background-color: @raisedHi; selection-color: @text; outline: 0;
}

QTextEdit, QPlainTextEdit, QTextBrowser {
    background: @ink; color: @text; border: 2px solid @line; border-top-color: @edge; border-left-color: @edge;
    border-radius: 2px; selection-background-color: @accent; selection-color: @ink;
}

QCheckBox, QRadioButton { color: @text; spacing: 10px; }
QCheckBox:disabled, QRadioButton:disabled { color: @faint; }
QCheckBox::indicator, QGroupBox::indicator, QTreeView::indicator, QListView::indicator, QTableView::indicator {
    width: 16px; height: 16px; border-radius: 0px; border: 2px solid @lineHi; border-top-color: @edge; border-left-color: @edge;
    background: @ink;
}
QCheckBox::indicator:hover, QGroupBox::indicator:hover { border-color: @accent; }
QCheckBox::indicator:checked, QGroupBox::indicator:checked, QTreeView::indicator:checked,
QListView::indicator:checked, QTableView::indicator:checked {
    background: @accent; border-color: @accentLo; border-top-color: @accentHi; border-left-color: @accentHi; image: url(:/yahu/check.svg);
}
QCheckBox::indicator:indeterminate, QTreeView::indicator:indeterminate {
    background: @accent; border-color: @accentLo; image: url(:/yahu/partial.svg);
}
QRadioButton::indicator {
    width: 16px; height: 16px; border-radius: 0px; border: 2px solid @lineHi; border-top-color: @edge; border-left-color: @edge;
    background: @ink;
}
QRadioButton::indicator:hover { border-color: @sky; }
QRadioButton::indicator:checked { background: qradialgradient(cx:0.5, cy:0.5, radius:0.5, fx:0.5, fy:0.5,
    stop:0 @sky, stop:0.55 @sky, stop:0.56 @ink, stop:1 @ink); border-color: @sky; }

QSlider::groove:horizontal { height: 6px; background: @ink; border: 2px solid @line; }
QSlider::sub-page:horizontal { background: @accent; }
QSlider::handle:horizontal {
    background: @raisedHi; width: 12px; margin: -8px 0; border: 2px solid @lineHi; border-bottom-color: @edge; border-right-color: @edge;
}
QSlider::handle:horizontal:hover { background: @accent; }

/* progress fills up in blocks */
QProgressBar {
    background: @ink; border: 2px solid @line; border-top-color: @edge; border-radius: 0px; color: @text;
    text-align: center; min-height: 10px; padding: 1px;
}
QProgressBar::chunk { width: 10px; margin: 1px; background: qlineargradient(x1:0, y1:0, x2:0, y2:1, stop:0 @accentHi, stop:0.4 @accent, stop:1 @accentLo); }

/* ---------- Containers: each kind has its own color stripe on top ---------- */
QGroupBox {
    border: 2px solid @line; border-top: 4px solid @sky; border-bottom-color: @edge; border-radius: 3px;
    margin-top: 22px; padding: 16px 12px 12px 12px; background: @surface;
}
QGroupBox::title {
    subcontrol-origin: margin; subcontrol-position: top left; left: 12px; padding: 0 4px;
    color: @sky; font-weight: 800;
}

QTabWidget::pane { border: 2px solid @line; border-top: 4px solid @accent; border-bottom-color: @edge; border-radius: 3px; background: @surface; top: -2px; }
QTabBar { qproperty-drawBase: 0; }
QTabBar::tab {
    background: @raised; color: @muted; padding: 8px 16px; margin: 0px 4px 0px 0px;
    border: 2px solid @line; border-top-color: @lineHi; border-bottom: none; border-radius: 0px; font-weight: 700;
}
QTabBar::tab:hover { color: @text; background: @raisedHi; }
QTabBar::tab:selected { color: @ink; background: @accent; border-color: @accentLo; border-top-color: @accentHi; }
QTabBar::tab:disabled { color: @faint; }

QSplitter::handle { background: @line; }
QSplitter::handle:horizontal { width: 2px; }
QSplitter::handle:vertical { height: 2px; }

QScrollArea { background: transparent; border: none; }
QScrollArea > QWidget > QWidget { background: transparent; }

/* ---------- Item views ---------- */
QAbstractItemView {
    background: @surface; alternate-background-color: @raised; color: @text;
    border: 2px solid @line; border-top-color: @edge; border-left-color: @edge; border-radius: 2px;
    selection-background-color: @raisedHi; selection-color: @text;
}
QAbstractItemView::item { padding: 5px; }
QAbstractItemView::item:hover { background: @raised; }
QAbstractItemView::item:selected { background: @raisedHi; color: @text; border-left: 3px solid @accent; }
QListView::item { border-radius: 0px; }
QTreeView::branch { background: transparent; }
QTreeView::branch:has-children:closed { image: url(:/yahu/chevron-right.svg); }
QTreeView::branch:has-children:open { image: url(:/yahu/chevron-down.svg); }
QHeaderView { background: transparent; border: none; }
QHeaderView::section {
    background: @raised; color: @muted; border: none; border-bottom: 2px solid @edge; border-right: 2px solid @line;
    padding: 8px 10px; font-weight: 700;
}
QHeaderView::section:hover { color: @text; }
QTableCornerButton::section { background: @raised; border: none; }

/* The instance grid sits on the animated backdrop and paints its own cards. */
InstanceView, InstanceView > QWidget { background: transparent; border: none; }

/* Settings and instance page navigation */
PageContainer QListView, PageDialog QListView {
    background: transparent; border: none; border-right: 2px solid @line; border-radius: 0px; padding: 6px 10px 6px 0px;
}
PageContainer QListView::item, PageDialog QListView::item {
    padding: 9px 12px; margin: 1px 0px; color: @muted; border: none; border-left: 4px solid transparent; border-radius: 0px;
}
PageContainer QListView::item:hover { background: @raised; color: @text; border-left-color: @lineHi; }
PageContainer QListView::item:selected { background: @raisedHi; color: @text; border-left-color: @accent; }

/* ---------- Scroll bars: a little stone block ---------- */
QScrollBar:vertical { background: transparent; width: 12px; margin: 2px; }
QScrollBar:horizontal { background: transparent; height: 12px; margin: 2px; }
QScrollBar::handle:vertical {
    background: @lineHi; min-height: 32px; border: 2px solid @lineHi; border-right-color: @edge; border-bottom-color: @edge; margin: 0px 1px;
}
QScrollBar::handle:horizontal {
    background: @lineHi; min-width: 32px; border: 2px solid @lineHi; border-right-color: @edge; border-bottom-color: @edge; margin: 1px 0px;
}
QScrollBar::handle:hover { background: @faint; }
QScrollBar::add-line, QScrollBar::sub-line { width: 0px; height: 0px; }
QScrollBar::add-page, QScrollBar::sub-page { background: transparent; }

/* Yahu pages */
QFrame#yahuPanel {
    background: @surface; border: 2px solid @line; border-top: 4px solid @sky; border-bottom: 4px solid @edge; border-radius: 3px;
}
QFrame#yahuPanel[yahuTone="grass"] { border-top-color: @accent; }
QFrame#yahuPanel[yahuTone="amethyst"] { border-top-color: @amethyst; }
QFrame#yahuPanel[yahuTone="gold"] { border-top-color: @gold; }
QFrame#yahuPanel QLabel { border: none; }

/* buttons that remove something are redstone red */
QPushButton[yahuDanger="true"] {
    background: @redstone; color: @ink; border-color: @redstoneLo; border-top-color: @redstoneHi; border-left-color: @redstoneHi;
    border-bottom-color: @redstoneDeep;
}
QPushButton[yahuDanger="true"]:hover { background: @redstoneHi; }
QPushButton[yahuDanger="true"]:pressed { background: @redstoneLo; }
QPushButton[yahuDanger="true"]:disabled { background: @surface; color: @faint; border-color: @surface; }
QLabel[yahuHint="true"] { color: @muted; }
QListWidget#yahuServerList { background: transparent; border: none; padding: 0px; }

QLabel { background: transparent; }
QLabel:disabled { color: @faint; }
)QSS");
    // MSVC caps a single string literal at 16 KB, so the glass layer is a second one
    qss += QStringLiteral(R"QSS(
/* ---- Glass: the clean look on top of everything above (later rules win). Hairlines of white, soft radii, see-through fills
   that work on the black window and on Fluid Glass alike. ---- */
QPushButton {
    background: rgba(255,255,255,0.07); color: @text; border: 1px solid rgba(255,255,255,0.11); border-radius: 9px;
    padding: 7px 16px; font-weight: 600;
}
QPushButton:hover { background: rgba(255,255,255,0.12); border-color: rgba(255,255,255,0.20); }
QPushButton:pressed { background: rgba(255,255,255,0.05); padding-top: 7px; border-bottom-width: 1px; }
QPushButton:disabled { color: @faint; background: rgba(255,255,255,0.03); border-color: rgba(255,255,255,0.06); }
QPushButton:checked { background: rgba(255,255,255,0.14); border-color: @accent; }
QPushButton:default { background: @accent; color: #ffffff; border: 1px solid @accentHi; }
QPushButton:default:hover { background: @accentHi; }
QPushButton:default:pressed { background: @accentLo; padding-top: 7px; }
QPushButton:default:disabled { background: rgba(255,255,255,0.06); color: @faint; border-color: rgba(255,255,255,0.08); }
QLineEdit, QPlainTextEdit, QTextEdit, QSpinBox, QDoubleSpinBox, QKeySequenceEdit {
    background: rgba(0,0,0,0.28); color: @text; border: 1px solid rgba(255,255,255,0.10); border-radius: 9px;
    padding: 7px 10px; selection-background-color: @accent; selection-color: #ffffff;
}
QLineEdit:focus, QPlainTextEdit:focus, QTextEdit:focus, QSpinBox:focus, QDoubleSpinBox:focus { border-color: @accent; }
QComboBox {
    background: rgba(255,255,255,0.07); color: @text; border: 1px solid rgba(255,255,255,0.11); border-radius: 9px;
    padding: 6px 12px;
}
QComboBox:hover { background: rgba(255,255,255,0.12); }
QComboBox QAbstractItemView {
    background: @surface; border: 1px solid rgba(255,255,255,0.12); border-radius: 10px; padding: 4px;
    selection-background-color: rgba(255,255,255,0.10); selection-color: @text;
}
QListView, QTreeView, QTableView, QListWidget, QTreeWidget, QTableWidget {
    background: rgba(255,255,255,0.035); border: 1px solid rgba(255,255,255,0.08); border-radius: 12px;
    alternate-background-color: rgba(255,255,255,0.02); selection-background-color: rgba(255,255,255,0.10); selection-color: @text;
}
QHeaderView::section {
    background: transparent; color: @muted; border: none; border-bottom: 1px solid rgba(255,255,255,0.08); padding: 7px 10px;
}
QTabWidget::pane { border: 1px solid rgba(255,255,255,0.08); border-radius: 12px; background: rgba(255,255,255,0.03); }
QGroupBox { border: 1px solid rgba(255,255,255,0.08); border-radius: 14px; background: rgba(255,255,255,0.03); }
QCheckBox::indicator, QGroupBox::indicator, QRadioButton::indicator, QListView::indicator, QTreeView::indicator {
    width: 16px; height: 16px; border: 1px solid rgba(255,255,255,0.25); background: rgba(0,0,0,0.25); border-radius: 5px;
}
QRadioButton::indicator { border-radius: 8px; }
QCheckBox::indicator:checked, QGroupBox::indicator:checked, QRadioButton::indicator:checked, QListView::indicator:checked, QTreeView::indicator:checked {
    background: @accent; border-color: @accentHi; image: url(:/yahu/check.svg);
}
QRadioButton::indicator { border-radius: 9px; }
QRadioButton::indicator:checked { image: none; width: 8px; height: 8px; border: 5px solid @accent; border-radius: 9px; background: #ffffff; }
QScrollBar:vertical { background: transparent; width: 10px; margin: 3px 2px; border: none; }
QScrollBar:horizontal { background: transparent; height: 10px; margin: 2px 3px; border: none; }
QScrollBar::handle:vertical { background: rgba(255,255,255,0.16); border: none; border-radius: 3px; min-height: 32px; }
QScrollBar::handle:horizontal { background: rgba(255,255,255,0.16); border: none; border-radius: 3px; min-width: 32px; }
QScrollBar::handle:hover { background: rgba(255,255,255,0.30); }
QScrollBar::add-line, QScrollBar::sub-line { width: 0px; height: 0px; border: none; background: transparent; }
QScrollBar::add-page, QScrollBar::sub-page { background: transparent; }
QMenu { background: @surface; border: 1px solid rgba(255,255,255,0.12); border-radius: 8px; padding: 6px; }
QMenu::item { padding: 7px 26px 7px 12px; border-radius: 6px; border-left: none; }
QMenu::item:selected { background: rgba(255,255,255,0.10); border-left: none; }
QToolTip { background: @surface; color: @text; border: 1px solid rgba(255,255,255,0.14); border-radius: 8px; padding: 6px 9px; }
QProgressBar {
    background: rgba(255,255,255,0.08); border: none; border-radius: 5px; color: @text; text-align: center; min-height: 10px;
}
QProgressBar::chunk { background: @accent; border-radius: 5px; width: 1px; margin: 0px; }
QGroupBox { margin-top: 26px; padding: 14px 14px 14px 14px; }
QGroupBox::title { color: @text; left: 6px; padding: 0 4px 6px 4px; font-weight: 700; }
QTabBar::tab {
    background: transparent; color: @muted; border: 1px solid transparent; border-radius: 10px; padding: 7px 15px; margin: 0px 4px 6px 0px;
    font-weight: 600;
}
QTabBar::tab:hover { background: rgba(255,255,255,0.06); color: @text; }
QTabBar::tab:selected { background: rgba(255,255,255,0.12); color: @text; border: 1px solid rgba(255,255,255,0.10); }
QTabWidget::pane { top: 0px; }
QSlider::groove:horizontal { height: 4px; background: rgba(255,255,255,0.12); border: none; border-radius: 2px; }
QSlider::sub-page:horizontal { background: @accent; border-radius: 2px; }
QSlider::handle:horizontal { background: #ffffff; width: 16px; height: 16px; margin: -6px 0; border: none; border-radius: 8px; }
QSlider::handle:horizontal:hover { background: @accentHi; }
QAbstractItemView::item { border-radius: 8px; }
QAbstractItemView::item:hover { background: rgba(255,255,255,0.05); }
QAbstractItemView::item:selected { background: rgba(255,255,255,0.11); border-left: none; }
QToolButton { border-radius: 9px; }
QToolButton:hover { background: rgba(255,255,255,0.08); }
PageContainer QListView, PageDialog QListView { background: transparent; border: none; padding: 4px 8px 4px 0px; }
PageContainer QListView::item, PageDialog QListView::item {
    border: 1px solid transparent; border-radius: 12px; padding: 9px 12px; margin: 1px 0px; color: @muted;
}
PageContainer QListView::item:hover, PageDialog QListView::item:hover { background: rgba(255,255,255,0.06); color: @text; border: 1px solid transparent; }
PageContainer QListView::item:selected, PageDialog QListView::item:selected {
    background: rgba(139,108,255,0.30); color: #ffffff; border: 1px solid rgba(196,181,253,0.28);
}
QFrame#yahuPanel, QFrame#yahuPanel[yahuTone="grass"], QFrame#yahuPanel[yahuTone="amethyst"], QFrame#yahuPanel[yahuTone="gold"] {
    background: rgba(255,255,255,0.045); border: 1px solid rgba(255,255,255,0.07); border-top: 1px solid rgba(255,255,255,0.13); border-radius: 20px;
}
QLineEdit#yahuSearch { border-radius: 15px; padding: 7px 8px; }
QPushButton#yahuPill { border-radius: 15px; padding: 7px 14px; }
)QSS");

    if (fluid) {
        // Liquid Glass controls: clear pills with a bright top edge (light from above) and a vivid accent gradient for the main
        // button; inputs sit a little sunk into the glass
        qss += QStringLiteral(R"QSS(
QPushButton {
    background: qlineargradient(x1:0, y1:0, x2:0, y2:1, stop:0 rgba(255,255,255,0.20), stop:1 rgba(255,255,255,0.07));
    border: 1px solid rgba(255,255,255,0.08); border-top-color: rgba(255,255,255,0.20); border-bottom-color: rgba(255,255,255,0.10);
    border-radius: 14px; padding: 8px 18px; color: #ffffff;
}
QPushButton:hover {
    background: qlineargradient(x1:0, y1:0, x2:0, y2:1, stop:0 rgba(255,255,255,0.28), stop:1 rgba(255,255,255,0.12));
    border-top-color: rgba(255,255,255,0.28);
}
QPushButton:pressed { background: rgba(255,255,255,0.08); border-top-color: rgba(255,255,255,0.25); }
QPushButton:default {
    background: qlineargradient(x1:0, y1:0, x2:1, y2:1, stop:0 #B794FF, stop:0.5 #8B5CF6, stop:1 #6D28D9);
    border: 1px solid rgba(255,255,255,0.14); border-top-color: rgba(255,255,255,0.32); color: #ffffff;
}
QPushButton:default:hover { background: qlineargradient(x1:0, y1:0, x2:1, y2:1, stop:0 #C7A8FF, stop:0.5 #9F75FF, stop:1 #7C3AED); }
QPushButton:default:pressed { background: qlineargradient(x1:0, y1:0, x2:1, y2:1, stop:0 #9A74F0, stop:1 #5B21B6); }
QPushButton:default:disabled, QPushButton:disabled { background: rgba(255,255,255,0.05); color: rgba(255,255,255,0.35); border-color: rgba(255,255,255,0.08); }
QLineEdit, QPlainTextEdit, QTextEdit, QSpinBox, QDoubleSpinBox, QComboBox {
    background: rgba(10,6,30,0.35); border: 1px solid rgba(255,255,255,0.07); border-top-color: rgba(0,0,0,0.35);
    border-bottom-color: rgba(255,255,255,0.10); border-radius: 12px; color: #ffffff;
}
QLineEdit:focus, QPlainTextEdit:focus, QTextEdit:focus, QComboBox:focus { border: 1px solid #A78BFA; }
QListView, QTreeView, QTableView, QListWidget, QTreeWidget, QTableWidget, QTabWidget::pane, QGroupBox {
    background: rgba(255,255,255,0.04); border: 1px solid rgba(255,255,255,0.07); border-top-color: rgba(255,255,255,0.12);
    border-radius: 16px;
}
QCheckBox::indicator:checked, QGroupBox::indicator:checked, QListView::indicator:checked, QTreeView::indicator:checked {
    background: qlineargradient(x1:0, y1:0, x2:1, y2:1, stop:0 #B794FF, stop:1 #7C3AED); border-color: rgba(255,255,255,0.25);
}
QMenu, QComboBox QAbstractItemView, QToolTip { background: #14111F; border: 1px solid rgba(255,255,255,0.10); }
QScrollBar::handle:vertical, QScrollBar::handle:horizontal { background: rgba(255,255,255,0.28); }
QPushButton#yahuChoice {
    background: qlineargradient(x1:0, y1:0, x2:0, y2:1, stop:0 rgba(255,255,255,0.14), stop:1 rgba(255,255,255,0.04));
    border: 1px solid rgba(255,255,255,0.07); border-top-color: rgba(255,255,255,0.18); border-radius: 18px;
}
QPushButton#yahuChoice:hover { background: qlineargradient(x1:0, y1:0, x2:0, y2:1, stop:0 rgba(255,255,255,0.22), stop:1 rgba(255,255,255,0.08)); }
QPushButton#yahuChoice:checked {
    background: qlineargradient(x1:0, y1:0, x2:1, y2:1, stop:0 rgba(167,139,250,0.45), stop:1 rgba(109,40,217,0.40));
    border: 1px solid rgba(183,148,255,0.45); border-top-color: rgba(255,255,255,0.30);
}
QPushButton#yahuMore { background: transparent; border: none; }
PageContainer QListView, PageDialog QListView, QListWidget#yahuServerList { background: transparent; border: none; }
PageContainer QMainWindow, PageDialog QMainWindow { background: transparent; }
QToolButton[popupMode="1"] {
    background: rgba(255,255,255,0.10); border: 1px solid rgba(255,255,255,0.10); border-radius: 14px; padding: 8px 28px 8px 16px; font-weight: 600;
}
QToolButton[popupMode="1"]:hover { background: rgba(255,255,255,0.17); }
QToolButton[popupMode="1"]:disabled { color: rgba(255,255,255,0.35); background: rgba(255,255,255,0.05); }
QToolButton::menu-button { border: none; width: 22px; background: transparent; }
QPushButton[yahuDanger="true"] {
    background: rgba(255,90,95,0.16); color: #FF9A9E; border: 1px solid rgba(255,90,95,0.30);
}
QPushButton[yahuDanger="true"]:hover { background: rgba(255,90,95,0.28); color: #ffffff; }
QPushButton[yahuDanger="true"]:pressed { background: rgba(255,90,95,0.12); }
)QSS");
    }
    // longer names first, so "@accentHi" isn't read as "@accent" + "Hi"
    const QList<std::pair<QString, QColor>> tokens = {
        { "@raisedHi", raisedHi },  { "@raised", raised },        { "@surface", surface },    { "@lineHi", lineHi },
        { "@line", line },          { "@accentHi", accentHi },    { "@accentLo", accentLo },  { "@accentDeep", accentLo.darker(150) },
        { "@accent", accent },      { "@muted", muted },          { "@faint", faint },        { "@text", text },
        { "@redstoneHi", redstone.lighter(125) }, { "@redstoneLo", redstone.darker(130) }, { "@redstoneDeep", redstone.darker(220) },
        { "@redstone", redstone },
        { "@gold", gold },          { "@sky", sky },              { "@amethyst", amethyst },  { "@edge", mix(ink, Qt::black, 0.55) },
        { "@ink", ink },
    };
    for (const auto& [token, color] : tokens) {
        qss.replace(token, color.name());
    }
    return qss;
}
