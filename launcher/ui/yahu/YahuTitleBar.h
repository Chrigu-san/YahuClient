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

// The launcher's own title bar: logo, name, and minimize / maximize / close drawn in the Yahu look. The main window is
// frameless on Windows, so this replaces the system bar. Dragging and the window edges are handled by the main window's
// native event (see MainWindow::nativeEvent); this widget only paints and answers where its buttons are.
class YahuTitleBar : public QWidget {
    Q_OBJECT
   public:
    static constexpr int kHeight = 40;
    enum Button { None = -1, Minimize, Maximize, Close, ButtonCount };

    // `window` is the main window the buttons act on; `parent` is where the bar is drawn (the window itself, or a page laid
    // over it, since the main window is disabled while a dialog is open).
    explicit YahuTitleBar(QWidget* window, QWidget* parent = nullptr);

    // Which button (if any) is at this point in the title bar's coordinates.
    Button buttonAt(const QPoint& pos) const;

   protected:
    void paintEvent(QPaintEvent* event) override;
    void mouseMoveEvent(QMouseEvent* event) override;
    void mousePressEvent(QMouseEvent* event) override;
    void mouseReleaseEvent(QMouseEvent* event) override;
    void mouseDoubleClickEvent(QMouseEvent* event) override;
    void leaveEvent(QEvent* event) override;
    bool eventFilter(QObject* watched, QEvent* event) override;

   private:
    QRect buttonRect(Button b) const;
    void paintFluid();
    void paintBlack(QPaintEvent* event);

    QWidget* m_window;
    Button m_hover = None;
    Button m_down = None;
};
