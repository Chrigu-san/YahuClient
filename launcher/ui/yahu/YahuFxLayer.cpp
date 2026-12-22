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

#include "YahuFxLayer.h"

#include <QAbstractItemView>
#include <QApplication>
#include <QMouseEvent>
#include <QPainter>
#include <QPointer>
#include <QStyleHints>
#include <QtMath>

#include "YahuStyle.h"

#ifdef Q_OS_WIN
#include <windows.h>

#include <dwmapi.h>
#pragma comment(lib, "dwmapi.lib")
#endif

using namespace YahuStyle;

namespace {
QPointer<YahuFxLayer> s_layer;
}  // namespace

YahuFxLayer::YahuFxLayer(QWidget* window) : QWidget(window)
{
    setAttribute(Qt::WA_TransparentForMouseEvents, true);
    setAttribute(Qt::WA_NoSystemBackground, true);
    setFocusPolicy(Qt::NoFocus);
    setGeometry(window->rect());
    window->installEventFilter(this);
    qApp->installEventFilter(this);
    m_timer.setInterval(16);
    m_timer.setTimerType(Qt::PreciseTimer);
    connect(&m_timer, &QTimer::timeout, this, &YahuFxLayer::tick);
    s_layer = this;

    YahuStyle::applyFont();
    connect(QGuiApplication::styleHints(), &QStyleHints::colorSchemeChanged, this, [] { YahuStyle::applyFont(); }, Qt::QueuedConnection);
}

void YahuFxLayer::burst(const QPoint& globalPos)
{
    if (s_layer) {
        s_layer->spawnRing(s_layer->mapFromGlobal(globalPos), 40.0);
    }
}

void YahuFxLayer::spawnRing(const QPointF& at, qreal size)
{
    m_rings.append({ at, 0.0, size });
    raise();
    if (!m_timer.isActive()) {
        m_frame.start();
        m_timer.start();
    }
}

bool YahuFxLayer::eventFilter(QObject* watched, QEvent* event)
{
    if (watched == parent() && event->type() == QEvent::Resize) {
        setGeometry(parentWidget()->rect());
        return false;
    }
    auto* w = qobject_cast<QWidget*>(watched);
    if (event->type() == QEvent::Polish) {
        if (auto* view = qobject_cast<QAbstractItemView*>(watched)) {
            // a list asked for its size before the style sheet reached it keeps rows that are too low, so it measures them again
            QMetaObject::invokeMethod(view, &QAbstractItemView::doItemsLayout, Qt::QueuedConnection);
        }
    }
#ifdef Q_OS_WIN
    if (w && event->type() == QEvent::Show && w->isWindow() && w->windowType() == Qt::Popup) {
        // menus and drop-down lists: Windows 11 cuts the window itself round (8 px, as in the style sheet); older ones ignore it
        const DWORD round = 2;  // DWMWCP_ROUND
        DwmSetWindowAttribute(reinterpret_cast<HWND>(w->winId()), 33 /* DWMWA_WINDOW_CORNER_PREFERENCE */, &round, sizeof(round));
    }
#endif
    if (!w || w->window() != window()) {
        return false;
    }
    if (event->type() == QEvent::MouseButtonPress) {
        auto* me = static_cast<QMouseEvent*>(event);
        // one burst per click, not one per widget in the propagation chain
        if (me->spontaneous() && w == QApplication::widgetAt(me->globalPosition().toPoint())) {
            spawnRing(mapFromGlobal(me->globalPosition()), 14.0);
        }
    }
    return false;
}

bool YahuFxLayer::nativeEvent(const QByteArray& eventType, void* message, qintptr* result)
{
#ifdef Q_OS_WIN
    // WA_TransparentForMouseEvents only works while the layer has no window of its own; if it gets one, tell
    // Windows to send the mouse to whatever lies underneath
    if (eventType == "windows_generic_MSG" && static_cast<MSG*>(message)->message == WM_NCHITTEST) {
        *result = HTTRANSPARENT;
        return true;
    }
#endif
    return QWidget::nativeEvent(eventType, message, result);
}

void YahuFxLayer::tick()
{
    const qreal step = qMin<qreal>(m_frame.restart(), 40.0) / 16.0;
    for (auto& r : m_rings) {
        r.t += 0.075 * step;  // about a quarter of a second
    }
    m_rings.erase(std::remove_if(m_rings.begin(), m_rings.end(), [](const Ring& r) { return r.t >= 1.0; }), m_rings.end());

    const QRect dirty = dirtyRect();
    update(dirty.united(m_lastDirty));
    m_lastDirty = dirty;
    if (m_rings.isEmpty()) {
        m_timer.stop();
    }
}

QRect YahuFxLayer::dirtyRect() const
{
    QRectF bounds;
    for (const auto& r : m_rings) {
        const qreal radius = r.maxRadius * r.t + 4;
        bounds |= QRectF(r.center - QPointF(radius, radius), QSizeF(radius * 2, radius * 2));
    }
    return bounds.toAlignedRect();
}

void YahuFxLayer::paintEvent(QPaintEvent*)
{
    QPainter p(this);
    p.setRenderHint(QPainter::Antialiasing, true);
    p.setBrush(Qt::NoBrush);
    for (const auto& r : m_rings) {
        // a ripple in glass: a thin ring that opens up and fades
        const qreal ease = 1.0 - qPow(1.0 - r.t, 3);
        const qreal radius = 3 + (r.maxRadius - 3) * ease;
        p.setPen(QPen(withAlpha(mix(accentHi, Qt::white, 0.5), (1.0 - r.t) * 0.6), 1.0 + 1.2 * (1.0 - r.t)));
        p.drawEllipse(r.center, radius, radius);
    }
}
