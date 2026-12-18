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
#include "YahuTitleBar.h"

#include <QEvent>
#include <QIcon>
#include <QMouseEvent>
#include <QPainter>
#include <QWindow>

#include "YahuStyle.h"

using namespace YahuStyle;

namespace {
constexpr int kButtonWidth = 48;
}

YahuTitleBar::YahuTitleBar(QWidget* window, QWidget* parent) : QWidget(parent ? parent : window), m_window(window)
{
    setFixedHeight(kHeight);
    setMouseTracking(true);
    // the maximize glyph follows the window state
    window->installEventFilter(this);
}

bool YahuTitleBar::eventFilter(QObject* watched, QEvent* event)
{
    if (watched == m_window && (event->type() == QEvent::WindowStateChange || event->type() == QEvent::WindowTitleChange ||
                                event->type() == QEvent::ActivationChange || event->type() == QEvent::Move)) {
        update();
    }
    return QWidget::eventFilter(watched, event);
}

QRect YahuTitleBar::buttonRect(Button b) const
{
    // from the right edge: close, maximize, minimize
    const int fromRight = ButtonCount - b;
    return QRect(width() - fromRight * kButtonWidth, 0, kButtonWidth, height());
}

YahuTitleBar::Button YahuTitleBar::buttonAt(const QPoint& pos) const
{
    for (int i = 0; i < ButtonCount; ++i) {
        if (buttonRect(Button(i)).contains(pos)) {
            return Button(i);
        }
    }
    return None;
}

void YahuTitleBar::mouseMoveEvent(QMouseEvent* event)
{
    const Button b = buttonAt(event->position().toPoint());
    if (b != m_hover) {
        m_hover = b;
        update();
    }
}

void YahuTitleBar::leaveEvent(QEvent*)
{
    m_hover = None;
    m_down = None;
    update();
}

void YahuTitleBar::mousePressEvent(QMouseEvent* event)
{
    if (event->button() == Qt::LeftButton) {
        m_down = buttonAt(event->position().toPoint());
        update();
        if (m_down == None && m_window->windowHandle() && !m_window->isMaximized()) {
            // drag the window by its bar (also from a page laid over it, where the native caption doesn't apply)
            m_window->windowHandle()->startSystemMove();
        }
    }
}

void YahuTitleBar::mouseDoubleClickEvent(QMouseEvent* event)
{
    if (event->button() == Qt::LeftButton && buttonAt(event->position().toPoint()) == None) {
        m_window->isMaximized() ? m_window->showNormal() : m_window->showMaximized();
    }
}

void YahuTitleBar::mouseReleaseEvent(QMouseEvent* event)
{
    const Button released = buttonAt(event->position().toPoint());
    const Button pressed = m_down;
    m_down = None;
    update();
    if (event->button() != Qt::LeftButton || released == None || released != pressed) {
        return;
    }
    switch (released) {
        case Minimize:
            m_window->showMinimized();
            break;
        case Maximize:
            if (m_window->isMaximized()) {
                m_window->showNormal();
            } else {
                m_window->showMaximized();
            }
            break;
        case Close:
            m_window->close();
            break;
        default:
            break;
    }
}

void YahuTitleBar::paintEvent(QPaintEvent*)
{
    QPainter p(this);
    p.setRenderHint(QPainter::Antialiasing, true);

    // a pane of black glass over the backdrop, with a hairline below
    if (fluid) {
        // the bar is the same glass as the window, a touch darker, with a fine light edge below
        paintGlass(p, rect(), this, 0.55);
        p.fillRect(QRectF(0, height() - 1, width(), 1), withAlpha(Qt::white, 0.09));
    } else {
        p.fillRect(rect(), withAlpha(Qt::black, 0.42));
        p.fillRect(QRectF(0, height() - 1, width(), 1), withAlpha(Qt::white, 0.06));
    }

    QIcon(QStringLiteral(":/yahu/logo.svg")).paint(&p, QRect(14, (height() - 20) / 2, 20, 20));
    QFont f = font();
    f.setPointSizeF(f.pointSizeF() - 0.5);
    f.setWeight(QFont::DemiBold);
    p.setFont(f);
    p.setPen(m_window->isActiveWindow() ? withAlpha(text, 0.9) : faint);
    p.drawText(QRect(44, 0, width() - 44 - kButtonWidth * ButtonCount, height()), Qt::AlignVCenter | Qt::AlignLeft, QStringLiteral("Yahu Client"));

    for (int i = 0; i < ButtonCount; ++i) {
        const Button b = Button(i);
        const QRect r = buttonRect(b);
        const bool hot = m_hover == b;
        if (hot) {
            // rounded pills, like the window controls on a Mac, instead of hard blocks
            const QColor fill = b == Close ? QColor(0xE8, 0x3A, 0x4A, m_down == b ? 255 : 230) : withAlpha(Qt::white, m_down == b ? 0.18 : 0.11);
            p.setPen(Qt::NoPen);
            p.setBrush(fill);
            p.drawRoundedRect(QRectF(r).adjusted(5, 6, -5, -6), 8, 8);
        }
        p.setPen(QPen(hot && b == Close ? QColor(Qt::white) : withAlpha(text, hot ? 1.0 : 0.72), 1.2, Qt::SolidLine, Qt::RoundCap, Qt::RoundJoin));
        p.setBrush(Qt::NoBrush);
        const QPointF c = QRectF(r).center();
        switch (b) {
            case Minimize:
                p.drawLine(QPointF(c.x() - 5, c.y() + 0.5), QPointF(c.x() + 5, c.y() + 0.5));
                break;
            case Maximize:
                if (m_window->isMaximized()) {
                    p.drawRoundedRect(QRectF(c.x() - 5, c.y() - 2, 7, 7), 1.5, 1.5);
                    p.drawLine(QPointF(c.x() - 2, c.y() - 4.5), QPointF(c.x() + 4, c.y() - 4.5));
                    p.drawLine(QPointF(c.x() + 4, c.y() - 4.5), QPointF(c.x() + 4, c.y() + 2));
                } else {
                    p.drawRoundedRect(QRectF(c.x() - 5, c.y() - 5, 10, 10), 2, 2);
                }
                break;
            case Close:
                p.drawLine(QPointF(c.x() - 5, c.y() - 5), QPointF(c.x() + 5, c.y() + 5));
                p.drawLine(QPointF(c.x() + 5, c.y() - 5), QPointF(c.x() - 5, c.y() + 5));
                break;
            default:
                break;
        }
    }
}
