// SPDX-License-Identifier: GPL-3.0-only
/*
 *  Prism Launcher - Minecraft Launcher
 *  Copyright (C) 2022 Sefa Eyeoglu <contact@scrumplex.net>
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
 *
 * This file incorporates work covered by the following copyright and
 * permission notice:
 *
 *      Copyright 2013-2021 MultiMC Contributors
 *
 *      Licensed under the Apache License, Version 2.0 (the "License");
 *      you may not use this file except in compliance with the License.
 *      You may obtain a copy of the License at
 *
 *          http://www.apache.org/licenses/LICENSE-2.0
 *
 *      Unless required by applicable law or agreed to in writing, software
 *      distributed under the License is distributed on an "AS IS" BASIS,
 *      WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *      See the License for the specific language governing permissions and
 *      limitations under the License.
 */

#include "InstanceDelegate.h"
#include <QApplication>
#include <QDebug>
#include <QPainter>
#include <QtMath>

#include <QIcon>
#include <QTextEdit>
#include "BaseInstance.h"
#include "InstanceList.h"
#include "InstanceView.h"
#include "MMCTime.h"
#include "ui/yahu/YahuInstanceInfo.h"
#include "ui/yahu/YahuStyle.h"

ListViewDelegate::ListViewDelegate(QObject* parent) : QStyledItemDelegate(parent) {}

namespace {
// Card metrics. The top inset leaves room for the hover lift so it never gets clipped.
constexpr int kLift = 5;
constexpr int kHeight = 88;
constexpr int kIconSize = 56;
constexpr int kPad = 16;
constexpr int kTextLeft = kPad + kIconSize + 16;
constexpr qreal kRadius = 22.0;

qreal easeOutCubic(qreal t)
{
    t = qBound(0.0, t, 1.0);
    return 1.0 - qPow(1.0 - t, 3);
}

QFont cardFont(const QStyleOptionViewItem& option)
{
    QFont font = option.font;
    font.setPointSizeF(font.pointSizeF() + 1);
    font.setWeight(QFont::DemiBold);
    return font;
}

void drawStatusDot(QPainter* painter, const QPointF& center, const QColor& color, qreal pulse)
{
    // pulse in [0, 1): a ring that opens up and fades around a solid dot
    const qreal ring = 3.5 + 6.0 * pulse;
    painter->setPen(QPen(YahuStyle::withAlpha(color, 0.7 * (1.0 - pulse)), 1.4));
    painter->setBrush(Qt::NoBrush);
    painter->drawEllipse(center, ring, ring);
    painter->setPen(Qt::NoPen);
    painter->setBrush(color);
    painter->drawEllipse(center, 3.5, 3.5);
}
}  // namespace

void ListViewDelegate::paint(QPainter* painter, const QStyleOptionViewItem& option, const QModelIndex& index) const
{
    using namespace YahuStyle;

    QStyleOptionViewItem opt = option;
    initStyleOption(&opt, index);
    opt.text = index.data().toString();

    const auto* view = qobject_cast<const InstanceView*>(opt.widget);
    const qreal hover = view ? easeOutCubic(view->hoverProgress(index)) : ((opt.state & QStyle::State_MouseOver) ? 1.0 : 0.0);
    const qreal intro = view ? easeOutCubic(view->introProgress(index)) : 1.0;
    if (intro <= 0.0) {
        return;
    }
    const bool selected = opt.state & QStyle::State_Selected;
    const bool enabled = opt.state & QStyle::State_Enabled;
    auto* instance = static_cast<BaseInstance*>(index.data(InstanceList::InstancePointerRole).value<void*>());
    const bool running = instance && instance->isRunning();
    const bool broken = instance && !running && (instance->hasCrashed() || instance->hasVersionBroken());

    painter->save();
    painter->setRenderHint(QPainter::Antialiasing, true);
    painter->setRenderHint(QPainter::SmoothPixmapTransform, true);
    painter->setOpacity(intro);

    // a long tile of glass: it fades and slides in, and rises a little under the mouse
    QRectF card = QRectF(opt.rect).adjusted(2, kLift, -2, -4);
    card.translate(0, (1.0 - intro) * 18.0 - hover * 3.0);

    if (fluid && opt.widget) {
        paintLiquidGlass(*painter, card, kRadius, opt.widget, 0.24 - 0.10 * hover, selected || running ? accent : QColor(), true);
        if (selected || running) {
            QLinearGradient tint(card.topLeft(), card.topRight());
            tint.setColorAt(0.0, withAlpha(accent, 0.30));
            tint.setColorAt(1.0, withAlpha(accent, 0.07));
            painter->fillPath(rounded(card, kRadius), tint);
        }
    } else {
        painter->setPen(Qt::NoPen);
        painter->setBrush(mix(raised, raisedHi, qMax(hover, selected ? 1.0 : 0.0)));
        painter->drawPath(rounded(card, kRadius));
        blockEdges(*painter, card, kRadius, 2.0, 0.8);
        if (selected || running) {
            painter->setPen(QPen(running ? gold : accent, 1.5));
            painter->setBrush(Qt::NoBrush);
            painter->drawPath(rounded(card.adjusted(1, 1, -1, -1), kRadius - 1));
        }
    }

    // the picture, with round corners that follow those of the card
    {
        const QRectF box(card.left() + kPad, card.center().y() - kIconSize / 2.0, kIconSize, kIconSize);
        painter->save();
        painter->setClipPath(rounded(box, 14), Qt::IntersectClip);
        painter->fillRect(box, withAlpha(Qt::black, 0.20));
        const qreal zoom = 2.0 * hover;
        const QPixmap pm = squareIcon(opt.icon, kIconSize, opt.widget ? opt.widget->devicePixelRatioF() : 1.0);
        painter->drawPixmap(box.adjusted(-zoom, -zoom, zoom, zoom), pm, QRectF(pm.rect()));
        painter->restore();
        painter->setPen(QPen(withAlpha(Qt::white, 0.08), 1.0));
        painter->setBrush(Qt::NoBrush);
        painter->drawPath(rounded(box.adjusted(0.5, 0.5, -0.5, -0.5), 14));
    }

    // name, then version and mod loader, then when it was played; the text makes room for the Play button
    const bool canPlay = instance && !running && instance->canLaunch();
    const qreal right = card.right() - kPad - (canPlay ? 50.0 * hover : 0.0) - (running ? 18.0 : 0.0);
    const QRectF area(card.left() + kTextLeft, card.top(), qMax(20.0, right - card.left() - kTextLeft), card.height());
    const QFont nameFont = cardFont(opt);
    const QFontMetricsF nm(nameFont);
    QFont small = opt.font;
    small.setPointSizeF(small.pointSizeF() - 0.5);
    const QFontMetricsF sm(small);
    qreal y = card.center().y() - (nm.height() + 2 + sm.height() * 2 + 1) / 2.0;
    painter->setFont(nameFont);
    painter->setPen(enabled ? text : faint);
    painter->drawText(QPointF(area.left(), y + nm.ascent()), nm.elidedText(opt.text, Qt::ElideRight, area.width()));
    y += nm.height() + 2;
    painter->setFont(small);
    painter->setPen(muted);
    painter->drawText(QPointF(area.left(), y + sm.ascent()), sm.elidedText(YahuInstanceInfo::of(instance).line(), Qt::ElideRight, area.width()));
    y += sm.height() + 1;
    if (instance) {
        const QString meta = running                       ? QObject::tr("Playing")
                             : broken                      ? QObject::tr("Needs attention")
                             : instance->lastLaunch() > 0 ? Time::relativeAgo(instance->lastLaunch())
                                                           : QObject::tr("Never played");
        painter->setPen(running ? gold : broken ? danger : mix(faint, muted, 0.35));
        painter->drawText(QPointF(area.left(), y + sm.ascent()), sm.elidedText(meta, Qt::ElideRight, area.width()));
    }
    if (running) {
        drawStatusDot(painter, QPointF(card.right() - 20, card.center().y()), gold, view ? view->pulsePhase() : 0.0);
    }

    // Play, right on the card
    if (canPlay && hover > 0.0) {
        const QRectF r = InstanceView::playButtonRect(QRectF(opt.rect)).translated((1.0 - hover) * 14.0, 0);
        const bool hot = view && r.contains(view->cursorPosition());
        painter->setOpacity(intro * hover);
        painter->setPen(Qt::NoPen);
        for (int i = 6; i >= 1; --i) {
            painter->setBrush(withAlpha(accent, (hot ? 0.07 : 0.035) * (1.0 - i / 7.0)));
            painter->drawEllipse(r.adjusted(-i, -i + 2, i, i + 2));
        }
        QLinearGradient fill(r.topLeft(), r.bottomRight());
        fill.setColorAt(0.0, hot ? mix(accentHi, Qt::white, 0.25) : accentHi);
        fill.setColorAt(1.0, hot ? accent : accentLo);
        painter->setBrush(fill);
        painter->drawEllipse(r);
        QLinearGradient rim(r.topLeft(), r.bottomLeft());
        rim.setColorAt(0.0, withAlpha(Qt::white, 0.40));
        rim.setColorAt(1.0, withAlpha(Qt::white, 0.08));
        painter->setPen(QPen(QBrush(rim), 1.0));
        painter->setBrush(Qt::NoBrush);
        painter->drawEllipse(r.adjusted(0.5, 0.5, -0.5, -0.5));
        const QColor glyph = qGray(accent.rgb()) > 150 ? ink : QColor(Qt::white);
        painter->setPen(QPen(glyph, 2.6, Qt::SolidLine, Qt::RoundCap, Qt::RoundJoin));
        painter->setBrush(glyph);
        const QPointF c = r.center();
        painter->drawPolygon(QPolygonF({ QPointF(c.x() - 3.2, c.y() - 5.4), QPointF(c.x() + 5.8, c.y()), QPointF(c.x() - 3.2, c.y() + 5.4) }));
    }

    painter->restore();
}

QSize ListViewDelegate::sizeHint(const QStyleOptionViewItem& option, const QModelIndex&) const
{
    const auto* view = qobject_cast<const InstanceView*>(option.widget);
    return QSize(view ? view->cardWidth() : InstanceView::kCardWidth, kLift + kHeight + 4);
}

class NoReturnTextEdit : public QTextEdit {
    Q_OBJECT
   public:
    explicit NoReturnTextEdit(QWidget* parent) : QTextEdit(parent)
    {
        setTextInteractionFlags(Qt::TextEditorInteraction);
        setHorizontalScrollBarPolicy(Qt::ScrollBarPolicy::ScrollBarAlwaysOff);
        setVerticalScrollBarPolicy(Qt::ScrollBarPolicy::ScrollBarAlwaysOff);
    }
    bool event(QEvent* event) override
    {
        auto eventType = event->type();
        if (eventType == QEvent::KeyPress || eventType == QEvent::KeyRelease) {
            QKeyEvent* keyEvent = static_cast<QKeyEvent*>(event);
            auto key = keyEvent->key();
            if ((key == Qt::Key_Return || key == Qt::Key_Enter) && eventType == QEvent::KeyPress) {
                emit editingDone();
                return true;
            }
            if (key == Qt::Key_Tab) {
                return true;
            }
        }
        return QTextEdit::event(event);
    }
   signals:
    void editingDone();
};

void ListViewDelegate::updateEditorGeometry(QWidget* editor,
                                            const QStyleOptionViewItem& option,
                                            [[maybe_unused]] const QModelIndex& index) const
{
    QRect textRect = option.rect;
    textRect.adjust(kTextLeft - 8, kLift + 14, -kPad, -18);
    editor->setGeometry(textRect);
}

void ListViewDelegate::setEditorData(QWidget* editor, const QModelIndex& index) const
{
    auto text = index.data(Qt::EditRole).toString();
    QTextEdit* realEditor = qobject_cast<NoReturnTextEdit*>(editor);
    realEditor->setAlignment(Qt::AlignLeft | Qt::AlignVCenter);
    realEditor->append(text);
    realEditor->selectAll();
    realEditor->document()->clearUndoRedoStacks();
}

void ListViewDelegate::setModelData(QWidget* editor, QAbstractItemModel* model, const QModelIndex& index) const
{
    QTextEdit* realEditor = qobject_cast<NoReturnTextEdit*>(editor);
    QString text = realEditor->toPlainText();
    const auto before = model->data(index).toString();
    if (model->setData(index, text)) {
        emit textChanged(before, model->data(index).toString());
    }
}

QWidget* ListViewDelegate::createEditor(QWidget* parent,
                                        [[maybe_unused]] const QStyleOptionViewItem& option,
                                        [[maybe_unused]] const QModelIndex& index) const
{
    auto editor = new NoReturnTextEdit(parent);
    connect(editor, &NoReturnTextEdit::editingDone, this, &ListViewDelegate::editingDone);
    return editor;
}

void ListViewDelegate::editingDone()
{
    NoReturnTextEdit* editor = qobject_cast<NoReturnTextEdit*>(sender());
    emit commitData(editor);
    emit closeEditor(editor);
}

#include "InstanceDelegate.moc"
