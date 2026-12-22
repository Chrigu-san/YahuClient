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

#include <QColor>
#include <QElapsedTimer>
#include <QList>
#include <QPointF>
#include <QTimer>
#include <QWidget>

// A click-through layer on top of the whole window: a small ring that opens up around every click, and in winter a little
// snow. The snow only falls while the launcher is in front and no game runs; behind a game it must not cost anything.
class YahuFxLayer : public QWidget {
    Q_OBJECT
   public:
    explicit YahuFxLayer(QWidget* window);

    // A bigger square for something that matters (e.g. pressing Play), at a global position.
    static void burst(const QPoint& globalPos);

    // The snow setting changed: start or stop it.
    static void refreshWinter();

   protected:
    void paintEvent(QPaintEvent* event) override;
    bool nativeEvent(const QByteArray& eventType, void* message, qintptr* result) override;
    bool eventFilter(QObject* watched, QEvent* event) override;

   private:
    struct Ring {
        QPointF center;
        qreal t;  // 0 -> 1
        qreal maxRadius;
    };

    struct Flake {
        QPointF at;
        qreal radius;
        qreal speed;  // pixels per second
        qreal phase;  // of its sway
        qreal alpha;
    };

    void spawnRing(const QPointF& at, qreal size);
    void tick();
    QRect dirtyRect() const;
    void updateSnow();
    void fall();

    QList<Ring> m_rings;
    QRect m_lastDirty;
    QTimer m_timer;
    QElapsedTimer m_frame;

    bool m_winter = false;
    QList<Flake> m_flakes;
    QTimer m_snowTimer;
    QElapsedTimer m_snowFrame;
};
