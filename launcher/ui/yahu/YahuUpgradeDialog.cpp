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

#include "YahuUpgradeDialog.h"

#include <QButtonGroup>
#include <QCheckBox>
#include <QComboBox>
#include <QDateTime>
#include <QDir>
#include <QHBoxLayout>
#include <QLabel>
#include <QLineEdit>
#include <QNetworkAccessManager>
#include <QNetworkReply>
#include <QProgressBar>
#include <QPushButton>
#include <QScrollArea>
#include <QStackedWidget>
#include <QVBoxLayout>

#include <algorithm>

#include "Application.h"
#include "BuildConfig.h"
#include "InstanceCopyTask.h"
#include "InstanceList.h"
#include "icons/IconList.h"
#include "meta/Index.h"
#include "meta/Version.h"
#include "meta/VersionList.h"
#include "minecraft/InstanceUpgrade.h"
#include "minecraft/MinecraftInstance.h"
#include "minecraft/PackProfile.h"
#include "minecraft/YahuMods.h"

#include "YahuCreateDialog.h"
#include "YahuStyle.h"

using namespace YahuStyle;

namespace {
const QString kMinecraft = QStringLiteral("net.minecraft");
constexpr int kCards = 4;
constexpr int kIcon = 36;

struct Loader {
    const char* id;
    const char* label;
    const char* uid;
};
constexpr Loader kLoaders[] = { { "fabric", "Fabric", "net.fabricmc.fabric-loader" },
                                { "quilt", "Quilt", "org.quiltmc.quilt-loader" },
                                { "forge", "Forge", "net.minecraftforge" },
                                { "neoforge", "NeoForge", "net.neoforged" } };

QLabel* heading(const QString& text, QWidget* parent)
{
    auto* label = new QLabel(text, parent);
    QFont f = label->font();
    f.setPointSizeF(f.pointSizeF() + 1.5);
    f.setWeight(QFont::DemiBold);
    label->setFont(f);
    return label;
}

QLabel* hint(const QString& text, QWidget* parent)
{
    auto* label = new QLabel(text, parent);
    label->setProperty("yahuHint", true);
    label->setWordWrap(true);
    return label;
}

QString chip(const QString& text, const QColor& color)
{
    return QStringLiteral("<span style=\"color:%1; font-weight:600;\">%2</span>").arg(color.name(), text.toHtmlEscaped());
}
}  // namespace

YahuUpgradeDialog::YahuUpgradeDialog(MinecraftInstance* instance, QWidget* parent)
    : QDialog(parent), m_instance(instance), m_upgrade(new InstanceUpgrade(this))
{
    setWindowTitle(tr("Update %1").arg(instance->name()));
    setMinimumSize(900, 620);  // big enough to always open as a page

    auto* pack = instance->getPackProfile();
    if (pack->rowCount() == 0) {
        (void)pack->reload(Net::Mode::Offline);
    }
    m_from = pack->getComponentVersion(kMinecraft);
    for (const auto& l : kLoaders) {
        const QString uid = QString::fromLatin1(l.uid);
        if (!pack->getComponentVersion(uid).isEmpty()) {
            m_loaderUid = uid;
            m_loader = QString::fromLatin1(l.id);
        }
    }
    m_loaderReady = m_loaderUid.isEmpty();

    setStyleSheet(QStringLiteral("QPushButton#yahuChoice { text-align: left; padding: 12px 16px; font-weight: 600; }"
                                 "QPushButton#yahuCreate { padding: 12px 34px; font-size: 15px; }"
                                 "QPushButton#yahuKeep { padding: 5px 12px; border-radius: 11px; }"
                                 "QPushButton#yahuKeep:checked { background: rgba(139,92,246,0.45); border: 1px solid rgba(196,181,253,0.45); }"));

    auto* outer = new QVBoxLayout(this);
    outer->setContentsMargins(0, 0, 0, 0);
    m_pages = new QStackedWidget(this);
    m_pages->addWidget(buildChoose());
    m_pages->addWidget(buildDone());
    outer->addWidget(m_pages, 1);

    // Enter always means the big button, whatever was clicked last
    for (auto* button : findChildren<QPushButton*>()) {
        button->setAutoDefault(button == m_go || button == m_playButton);
    }

    connect(m_upgrade, &InstanceUpgrade::progress, this, [this](const QString& text, int done, int total) { showProgress(text, done, total); });
    connect(m_upgrade, &InstanceUpgrade::checked, this, [this](const QString& error) {
        m_checking = false;
        m_checkError = error;
        rebuildList();
        updateState();
    });
    connect(m_upgrade, &InstanceUpgrade::downloaded, this, [this](const QString& error) {
        if (m_phase != Phase::Download) {
            return;
        }
        if (!error.isEmpty()) {
            m_checkError = error;
            setPhase(Phase::Choose);
            return;
        }
        if (m_copy->isChecked()) {
            copyInstance();
        } else {
            applyTo(m_instance);
        }
    });

    loadLists();
    updateState();
}

YahuUpgradeDialog::~YahuUpgradeDialog()
{
    m_upgrade->cancel();
}

QWidget* YahuUpgradeDialog::buildChoose()
{
    auto* page = new QWidget(this);
    auto* outer = new QVBoxLayout(page);
    outer->setContentsMargins(0, 0, 0, 0);

    m_inputs = new QWidget(page);
    auto* center = new QHBoxLayout(m_inputs);
    center->setContentsMargins(0, 0, 0, 0);
    center->addStretch(1);
    auto* column = new QWidget(m_inputs);
    column->setMaximumWidth(780);
    column->setMinimumWidth(560);
    center->addWidget(column, 6);
    center->addStretch(1);
    outer->addWidget(m_inputs, 1);

    auto* col = new QVBoxLayout(column);
    col->setContentsMargins(0, 10, 0, 4);
    col->setSpacing(9);

    // 1. where to
    col->addWidget(heading(tr("Update to"), column));
    auto* cards = new QHBoxLayout;
    cards->setSpacing(10);
    m_cards = new QButtonGroup(this);
    for (int i = 0; i < kCards; ++i) {
        auto* card = new QPushButton(column);
        card->setObjectName(QStringLiteral("yahuChoice"));
        card->setCheckable(true);
        card->setCursor(Qt::PointingHandCursor);
        card->setMinimumHeight(62);
        card->hide();
        m_cards->addButton(card, i);
        m_cardButtons << card;
        cards->addWidget(card, 1);
    }
    connect(m_cards, &QButtonGroup::idClicked, this, [this](int id) {
        m_other->setCurrentIndex(0);
        choose(m_cardVersions.value(id));
    });
    col->addLayout(cards);
    m_other = new QComboBox(column);
    m_other->setMinimumWidth(200);
    connect(m_other, &QComboBox::activated, this, [this](int index) {
        if (index > 0) {
            choose(m_other->itemText(index));
        }
    });

    // 2. a copy or in place
    auto* copyRow = new QHBoxLayout;
    copyRow->setSpacing(10);
    m_copy = new QCheckBox(tr("Keep the old one, update a copy named"), column);
    m_copy->setToolTip(tr("Worlds opened in a newer Minecraft can't go back. With a copy, the old instance stays exactly as it is."));
    connect(m_copy, &QCheckBox::toggled, this, &YahuUpgradeDialog::updateState);
    copyRow->addWidget(m_copy);
    m_name = new QLineEdit(column);
    m_name->setMaximumWidth(240);
    connect(m_name, &QLineEdit::textEdited, this, [this] {
        m_nameEdited = true;
        updateState();
    });
    copyRow->addWidget(m_name, 1);
    copyRow->addStretch(1);
    copyRow->addWidget(m_other);
    col->addLayout(copyRow);
    col->addSpacing(8);

    // 3. what happens to every mod
    auto* modsRow = new QHBoxLayout;
    modsRow->addWidget(heading(tr("Mods"), column));
    modsRow->addSpacing(10);
    m_summary = new QLabel(column);
    m_summary->setTextFormat(Qt::RichText);
    modsRow->addWidget(m_summary, 1);
    m_retry = new QPushButton(tr("Try again"), column);
    m_retry->setCursor(Qt::PointingHandCursor);
    connect(m_retry, &QPushButton::clicked, this, &YahuUpgradeDialog::recheck);
    modsRow->addWidget(m_retry);
    col->addLayout(modsRow);

    auto* scroll = new QScrollArea(column);
    scroll->setWidgetResizable(true);
    scroll->setFrameShape(QFrame::NoFrame);
    scroll->setHorizontalScrollBarPolicy(Qt::ScrollBarAlwaysOff);
    scroll->setStyleSheet(QStringLiteral("QScrollArea { background: rgba(0,0,0,0.18); border: 1px solid rgba(255,255,255,0.05); border-radius: 16px; }"
                                         "QScrollArea > QWidget > QWidget { background: transparent; }"));
    m_list = new QWidget(scroll);
    m_rows = new QVBoxLayout(m_list);
    m_rows->setContentsMargins(10, 8, 10, 8);
    m_rows->setSpacing(0);
    m_rows->addStretch(1);
    scroll->setWidget(m_list);
    col->addWidget(scroll, 1);

    // footer
    auto* footer = new QHBoxLayout;
    footer->setContentsMargins(24, 6, 24, 4);
    footer->setSpacing(18);
    auto* progress = new QVBoxLayout;
    progress->setSpacing(6);
    m_status = hint(QString(), page);
    progress->addWidget(m_status);
    m_bar = new QProgressBar(page);
    m_bar->setTextVisible(false);
    m_bar->setFixedHeight(8);
    m_bar->setStyleSheet(QStringLiteral("QProgressBar { min-height: 8px; border-radius: 4px; } QProgressBar::chunk { border-radius: 4px; }"));
    progress->addWidget(m_bar);
    footer->addLayout(progress, 1);
    m_go = new QPushButton(tr("Update"), page);
    m_go->setObjectName(QStringLiteral("yahuCreate"));
    m_go->setDefault(true);
    m_go->setCursor(Qt::PointingHandCursor);
    connect(m_go, &QPushButton::clicked, this, &YahuUpgradeDialog::start);
    footer->addWidget(m_go);
    outer->addLayout(footer);
    return page;
}

QWidget* YahuUpgradeDialog::buildDone()
{
    auto* page = new QWidget(this);
    auto* col = new QVBoxLayout(page);
    col->addStretch(2);
    auto* icon = new QLabel(page);
    icon->setPixmap(squareIcon(APPLICATION->icons()->getIcon(m_instance->iconKey()), 96, devicePixelRatioF()));
    icon->setAlignment(Qt::AlignCenter);
    col->addWidget(icon);
    col->addSpacing(14);
    m_doneTitle = new QLabel(page);
    m_doneTitle->setFont(displayFont(22, QFont::Bold));
    m_doneTitle->setAlignment(Qt::AlignCenter);
    m_doneTitle->setWordWrap(true);
    col->addWidget(m_doneTitle);
    auto* textRow = new QHBoxLayout;
    textRow->addStretch(1);
    m_doneText = hint(QString(), page);
    m_doneText->setAlignment(Qt::AlignCenter);
    m_doneText->setMinimumWidth(520);
    m_doneText->setMaximumWidth(620);
    textRow->addWidget(m_doneText, 3);
    textRow->addStretch(1);
    col->addLayout(textRow);
    col->addSpacing(18);
    auto* buttons = new QHBoxLayout;
    buttons->setSpacing(12);
    buttons->addStretch(1);
    m_playButton = new QPushButton(tr("Play now"), page);
    m_playButton->setObjectName(QStringLiteral("yahuCreate"));
    m_playButton->setCursor(Qt::PointingHandCursor);
    connect(m_playButton, &QPushButton::clicked, this, [this] {
        m_play = true;
        accept();
    });
    buttons->addWidget(m_playButton);
    m_doneButton = new QPushButton(tr("Done"), page);
    m_doneButton->setObjectName(QStringLiteral("yahuCreate"));
    m_doneButton->setCursor(Qt::PointingHandCursor);
    connect(m_doneButton, &QPushButton::clicked, this, &QDialog::accept);
    buttons->addWidget(m_doneButton);
    buttons->addStretch(1);
    col->addLayout(buttons);
    col->addStretch(3);
    return page;
}

// ---- choosing

bool YahuUpgradeDialog::sameVersion() const
{
    return m_to == m_from;
}

BaseVersion::Ptr YahuUpgradeDialog::loaderBuild() const
{
    return m_loaderUid.isEmpty() || !m_loaderReady ? BaseVersion::Ptr() : YahuCreateDialog::newestLoader(m_loaderUid, m_to);
}

void YahuUpgradeDialog::loadLists()
{
    const auto load = [this](const QString& uid, bool* ready, auto then) {
        auto list = APPLICATION->metadataIndex()->get(uid);
        if (list->isLoaded()) {
            *ready = true;
            then();
            return;
        }
        auto task = list->getLoadTask();
        connect(task.get(), &Task::finished, this, [this, list, ready, then] {
            *ready = list->isLoaded();
            if (!*ready) {
                m_checkError = tr("The version list could not be loaded. Check your internet connection.");
            }
            then();
        });
        if (!task->isRunning()) {
            task->start();
        }
    };
    if (!m_loaderUid.isEmpty()) {
        load(m_loaderUid, &m_loaderReady, [this] { updateState(); });
    }
    load(kMinecraft, &m_versionsReady, [this] { fillVersions(); });
}

void YahuUpgradeDialog::fillVersions()
{
    if (!m_versionsReady) {
        updateState();
        return;
    }
    auto list = APPLICATION->metadataIndex()->get(kMinecraft);
    QList<Meta::Version::Ptr> releases;
    qint64 now = 0;
    for (int i = 0; i < list->count(); ++i) {
        auto v = std::dynamic_pointer_cast<Meta::Version>(list->at(i));
        if (!v) {
            continue;
        }
        if (v->descriptor() == m_from) {
            now = v->rawTime();
        }
        if (v->type() == QStringLiteral("release")) {
            releases << v;
        }
    }
    std::sort(releases.begin(), releases.end(), [](const auto& a, const auto& b) { return a->rawTime() > b->rawTime(); });
    // only forward: worlds and settings of a newer Minecraft don't work in an older one
    QStringList newer;
    for (const auto& v : releases) {
        if (v->rawTime() > now && v->descriptor() != m_from) {
            newer << v->descriptor();
        }
    }

    // the version the Yahu mods are made for is the best guess, also when that means to stay; otherwise the newest one
    const bool yahu = newer.contains(YahuMods::kMinecraftPrefix) && m_loader == QLatin1String("fabric");
    m_cardVersions.clear();
    if (yahu) {
        m_cardVersions << YahuMods::kMinecraftPrefix;
    }
    for (const QString& v : newer) {
        if (m_cardVersions.size() < kCards - 1 && !m_cardVersions.contains(v)) {
            m_cardVersions << v;
        }
    }
    if (m_from == YahuMods::kMinecraftPrefix && m_loader == QLatin1String("fabric")) {
        m_cardVersions.prepend(m_from);
    } else {
        m_cardVersions << m_from;
    }
    for (int c = 0; c < kCards; ++c) {
        auto* card = m_cardButtons[c];
        card->setVisible(c < m_cardVersions.size());
        if (c >= m_cardVersions.size()) {
            continue;
        }
        const QString v = m_cardVersions[c];
        const QString sub = v == m_from                                        ? tr("Stay here, new mods only")
                            : v == YahuMods::kMinecraftPrefix && yahu          ? tr("Yahu mods ready")
                            : v == newer.value(0)                              ? tr("Newest")
                                                                               : tr("Release");
        card->setText(QStringLiteral("%1\n%2").arg(v, sub));
    }
    m_other->clear();
    m_other->addItem(tr("Another version"));
    m_other->addItems(newer);
    m_other->setVisible(newer.size() > kCards - 1);

    m_cardButtons.first()->setChecked(true);
    choose(m_cardVersions.first());
}

void YahuUpgradeDialog::choose(const QString& version)
{
    if (version.isEmpty() || (version == m_to && !m_checking && m_checkError.isEmpty())) {
        return;
    }
    m_to = version;
    const int card = int(m_cardVersions.indexOf(version));
    m_cards->setExclusive(false);
    for (int i = 0; i < m_cardButtons.size(); ++i) {
        m_cardButtons[i]->setChecked(i == card);
    }
    m_cards->setExclusive(true);

    m_copy->setChecked(!sameVersion());
    if (!m_nameEdited) {
        QString name = m_instance->name();
        if (!sameVersion() && name.contains(m_from)) {
            name.replace(m_from, m_to);
        } else {
            name += sameVersion() ? tr(" (copy)") : QStringLiteral(" ") + m_to;
        }
        m_name->setText(name);
    }
    recheck();
}

void YahuUpgradeDialog::recheck()
{
    m_checkError.clear();
    if (!m_versionsReady) {
        loadLists();
        return;
    }
    if (m_loader.isEmpty()) {
        m_checking = false;
        rebuildList();
        updateState();
        return;
    }
    m_checking = true;
    rebuildList();
    updateState();
    m_upgrade->check(m_instance->modsRoot(), m_to, m_loader, sameVersion());
}

void YahuUpgradeDialog::rebuildList()
{
    while (m_rows->count() > 1) {
        QLayoutItem* item = m_rows->takeAt(0);
        if (item->widget()) {
            item->widget()->hide();
            item->widget()->deleteLater();
        }
        delete item;
    }
    const auto info = [this](const QString& text) {
        auto* label = hint(text, m_list);
        label->setAlignment(Qt::AlignCenter);
        label->setMinimumHeight(120);
        m_rows->insertWidget(0, label);
    };
    m_summary->clear();
    if (m_checking) {
        info(tr("Checking which mods have a build for Minecraft %1…").arg(m_to));
        return;
    }
    const auto& mods = m_upgrade->mods();
    if (m_loader.isEmpty() || mods.isEmpty()) {
        info(m_checkError.isEmpty() ? tr("This instance has no mods. Only Minecraft itself gets updated.") : m_checkError);
        return;
    }
    if (!m_checkError.isEmpty()) {
        info(m_checkError);
        return;
    }

    using State = InstanceUpgrade::State;
    int at = 0;
    for (int i = 0; i < mods.size(); ++i) {
        const auto& mod = mods[i];
        auto* row = new QWidget(m_list);
        auto* h = new QHBoxLayout(row);
        h->setContentsMargins(4, 6, 4, 6);
        h->setSpacing(12);

        auto* icon = new QLabel(row);
        icon->setFixedSize(kIcon, kIcon);
        icon->setAlignment(Qt::AlignCenter);
        icon->setStyleSheet(QStringLiteral("background: rgba(255,255,255,0.06); border-radius: 10px;"));
        loadIcon(mod.iconUrl, icon);
        h->addWidget(icon);

        auto* texts = new QVBoxLayout;
        texts->setSpacing(1);
        auto* title = new QLabel(row);
        title->setText(title->fontMetrics().elidedText(mod.title, Qt::ElideRight, 360));
        QFont f = title->font();
        f.setWeight(QFont::DemiBold);
        title->setFont(f);
        texts->addWidget(title);
        QString detail;
        switch (mod.state) {
            case State::Update:
                detail = tr("%1  →  %2").arg(mod.oldVersion, mod.newVersion);
                break;
            case State::Added:
                detail = tr("New: another mod needs it");
                break;
            case State::Fits:
                detail = mod.oldVersion;
                break;
            case State::Missing:
                detail = sameVersion() ? tr("No newer build") : tr("No build for Minecraft %1 yet").arg(m_to);
                break;
            case State::Unknown:
                detail = tr("Not on Modrinth or CurseForge");
                break;
        }
        if (!mod.enabled()) {
            detail += tr("  ·  stays turned off");
        }
        auto* sub = new QLabel(row);
        sub->setProperty("yahuHint", true);
        sub->setText(sub->fontMetrics().elidedText(detail, Qt::ElideRight, 430));
        sub->setToolTip(detail);
        texts->addWidget(sub);
        h->addLayout(texts, 1);

        const bool decision = !sameVersion() && mod.enabled() && (mod.state == State::Missing || mod.state == State::Unknown);
        if (decision) {
            auto* keep = new QPushButton(mod.keep ? tr("Stays on") : tr("Turned off"), row);
            keep->setObjectName(QStringLiteral("yahuKeep"));
            keep->setCheckable(true);
            keep->setAutoDefault(false);
            keep->setChecked(mod.keep);
            keep->setFixedWidth(108);
            keep->setCursor(Qt::PointingHandCursor);
            keep->setToolTip(tr("Click to keep it on anyway. If Minecraft doesn't start then, turn it off again."));
            connect(keep, &QPushButton::toggled, this, [this, i, keep](bool on) {
                m_upgrade->setKeep(i, on);
                keep->setText(on ? tr("Stays on") : tr("Turned off"));
                updateState();
            });
            h->addWidget(keep);
        } else {
            const bool changes = mod.state == State::Update || mod.state == State::Added;
            auto* state = new QLabel(chip(mod.state == State::Update  ? tr("Update")
                                          : mod.state == State::Added ? tr("New")
                                          : mod.state == State::Fits  ? tr("Up to date")
                                                                      : tr("Stays"),
                                          changes ? accentHi : muted),
                                     row);
            state->setTextFormat(Qt::RichText);
            h->addWidget(state);
        }
        m_rows->insertWidget(at++, row);
    }
}

void YahuUpgradeDialog::updateState()
{
    m_name->setVisible(m_copy->isChecked());
    m_copy->setText(m_copy->isChecked() ? tr("Keep the old one, update a copy named") : tr("Keep the old one and update a copy"));
    m_retry->setVisible(m_phase == Phase::Choose && !m_checking && !m_checkError.isEmpty());

    using State = InstanceUpgrade::State;
    const bool listed = !m_checking && m_checkError.isEmpty() && !m_loader.isEmpty();
    if (listed) {
        const int off = m_upgrade->turnedOff();
        QStringList parts;
        const int updates = m_upgrade->count(State::Update), added = m_upgrade->count(State::Added), fits = m_upgrade->count(State::Fits);
        parts << chip(updates == 1 ? tr("1 update") : tr("%1 updates").arg(updates), accentHi);
        if (added > 0) {
            parts << chip(tr("%1 new").arg(added), accentHi);
        }
        if (fits > 0) {
            parts << chip(tr("%1 up to date").arg(fits), muted);
        }
        if (off > 0) {
            parts << chip(tr("%1 will be turned off").arg(off), QColor(0xFF, 0xB4, 0xB8));
        }
        m_summary->setText(parts.join(QStringLiteral("<span style=\"color:%1;\"> &nbsp;·&nbsp; </span>").arg(faint.name())));
    } else {
        m_summary->clear();
    }
    if (m_phase != Phase::Choose) {
        return;
    }

    QString status;
    if (m_instance->isRunning() && !m_copy->isChecked()) {
        status = tr("This instance is running. Close Minecraft first, or update a copy.");
    } else if (!m_versionsReady || !m_loaderReady) {
        status = m_checkError.isEmpty() ? tr("Loading versions…") : m_checkError;
    } else if (!m_loaderUid.isEmpty() && !m_to.isEmpty() && !loaderBuild()) {
        status = tr("The mod loader has no build for Minecraft %1 yet.").arg(m_to);
    }
    bool ready = status.isEmpty() && !m_checking && m_checkError.isEmpty() && !m_to.isEmpty() &&
                 (!m_copy->isChecked() || !m_name->text().trimmed().isEmpty());
    if (ready && sameVersion() && m_upgrade->count(State::Update) == 0) {
        status = tr("Everything is up to date.");
        ready = false;
    }
    m_bar->setVisible(m_checking);
    if (m_checking) {
        m_bar->setRange(0, 0);
        if (status.isEmpty()) {
            status = m_status->text();
        }
    }
    m_status->setText(status);
    m_go->setEnabled(ready);
    m_go->setText(sameVersion() ? tr("Update mods") : tr("Update to %1").arg(m_to));
}

// ---- doing it

void YahuUpgradeDialog::setPhase(Phase phase)
{
    m_phase = phase;
    const bool working = phase == Phase::Download || phase == Phase::Copy || phase == Phase::Apply;
    m_inputs->setEnabled(!working);
    m_go->setVisible(true);
    if (working) {
        m_go->setEnabled(false);
        m_go->setText(tr("Updating…"));
        m_bar->show();
    } else {
        m_bar->hide();
        m_bar->reset();
    }
    if (phase == Phase::Choose) {
        const QString error = m_checkError;
        m_checkError.clear();  // the list itself is still good
        updateState();
        if (!error.isEmpty()) {
            m_status->setText(error);
        }
    }
    m_pages->setCurrentIndex(phase == Phase::Done ? 1 : 0);
}

void YahuUpgradeDialog::showProgress(const QString& text, qint64 done, qint64 total)
{
    m_status->setText(text);
    if (total <= 0) {
        m_bar->setRange(0, 0);
    } else {
        m_bar->setRange(0, 1000);
        m_bar->setValue(int(std::clamp<qint64>(done * 1000 / total, 0, 1000)));
    }
}

void YahuUpgradeDialog::start()
{
    if (!m_instance || m_phase != Phase::Choose) {
        return;
    }
    m_temp = std::make_unique<QTemporaryDir>();
    if (!m_temp->isValid()) {
        m_status->setText(tr("There is no room for temporary files."));
        return;
    }
    setPhase(Phase::Download);
    m_upgrade->download(m_temp->path());
}

void YahuUpgradeDialog::copyInstance()
{
    setPhase(Phase::Copy);
    showProgress(tr("Copying the instance…"), 0, 0);
    auto* copy = new InstanceCopyTask(m_instance, InstanceCopyPrefs{});
    copy->setName(m_name->text().trimmed());
    copy->setGroup(APPLICATION->instances()->getInstanceGroup(m_instance->id()));
    copy->setIcon(m_instance->iconKey());

    QSet<QString> before;
    for (int i = 0; i < APPLICATION->instances()->count(); ++i) {
        before << APPLICATION->instances()->at(i)->id();
    }
    m_copyTask.reset(APPLICATION->instances()->wrapInstanceTask(copy));
    connect(m_copyTask.get(), &Task::progress, this, [this](qint64 done, qint64 total) {
        if (m_phase == Phase::Copy) {
            showProgress(tr("Copying the instance, with worlds and settings…"), done, total);
        }
    });
    const auto stopped = [this](const QString& reason) {
        m_checkError = reason;
        setPhase(Phase::Choose);
    };
    connect(m_copyTask.get(), &Task::failed, this, stopped);
    connect(m_copyTask.get(), &Task::aborted, this, [stopped] { stopped(tr("Stopped. Nothing was changed.")); });
    connect(m_copyTask.get(), &Task::succeeded, this, [this, before, stopped] {
        for (int i = 0; i < APPLICATION->instances()->count(); ++i) {
            auto* mc = dynamic_cast<MinecraftInstance*>(APPLICATION->instances()->at(i));
            if (mc && !before.contains(mc->id())) {
                applyTo(mc);
                return;
            }
        }
        stopped(tr("The copy could not be found."));
    });
    m_copyTask->start();
}

void YahuUpgradeDialog::applyTo(MinecraftInstance* target)
{
    setPhase(Phase::Apply);
    showProgress(tr("Putting the new mods in…"), 0, 0);
    const bool inPlace = target == m_instance;

    // in place, the replaced files stay around in the instance folder; a copy still has the old instance next to it
    const QString backup = inPlace && m_upgrade->count(InstanceUpgrade::State::Update) > 0
                               ? QDir(target->instanceRoot())
                                     .filePath(QStringLiteral("mods-backup/") + QDateTime::currentDateTime().toString(QStringLiteral("yyyy-MM-dd HH-mm-ss")))
                               : QString();
    QStringList problems;
    if (!m_loader.isEmpty()) {
        problems = InstanceUpgrade::apply(m_upgrade->mods(), target->modsRoot(), m_temp->path(), backup, sameVersion());
        InstanceUpgrade::writeIndex(m_upgrade->mods(), target->modsRoot());
    }

    auto* pack = target->getPackProfile();
    if (pack->rowCount() == 0) {
        (void)pack->reload(Net::Mode::Offline);
    }
    if (const auto build = loaderBuild(); build && (!sameVersion() || m_loader == QLatin1String("fabric") || m_loader == QLatin1String("quilt"))) {
        pack->setComponentVersion(m_loaderUid, build->descriptor());
    }
    if (!sameVersion()) {
        // like changing the version by hand: let the launcher pick the right Java again
        auto* settings = target->settings();
        if (APPLICATION->settings()->get("AutomaticJavaSwitch").toBool() && settings->get("AutomaticJava").toBool() &&
            settings->get("OverrideJavaLocation").toBool()) {
            settings->set("OverrideJavaLocation", false);
            settings->set("JavaPath", "");
        }
        pack->setComponentVersion(kMinecraft, m_to, true);
    }
    showProgress(tr("Getting Minecraft %1 ready…").arg(m_to), 0, 0);
    pack->resolve(Net::Mode::Online);
    const QString id = target->id();
    const auto done = [this, id, problems] {
        auto* mc = dynamic_cast<MinecraftInstance*>(APPLICATION->instances()->getInstanceById(id));
        if (mc && m_phase == Phase::Apply) {
            mc->getPackProfile()->saveNow();
            finish(mc, problems);
        }
    };
    if (auto task = pack->getCurrentTask(); task && task->isRunning()) {
        connect(task.get(), &Task::finished, this, done, Qt::QueuedConnection);
    } else {
        done();
    }
}

void YahuUpgradeDialog::finish(MinecraftInstance* target, const QStringList& problems)
{
    m_resultId = target->id();
    m_temp.reset();
    using State = InstanceUpgrade::State;
    m_doneTitle->setText(tr("%1 is ready").arg(target->name()));
    QStringList lines;
    if (!m_loader.isEmpty()) {
        lines << tr("%1 updated.").arg(modCount(m_upgrade->count(State::Update)));
    }
    if (!sameVersion()) {
        QStringList off;
        for (const auto& mod : m_upgrade->mods()) {
            if ((mod.state == State::Missing || mod.state == State::Unknown) && mod.enabled() && !mod.keep) {
                off << mod.title;
            }
        }
        if (!off.isEmpty()) {
            const int more = int(off.size()) - 12;
            lines << tr("Turned off, because they have no build for Minecraft %1 yet: %2").arg(m_to, off.mid(0, 12).join(QStringLiteral(", "))) +
                         (more > 0 ? tr(" and %1 more").arg(more) : QString()) + QLatin1Char('.');
        }
    }
    if (!problems.isEmpty()) {
        lines << tr("Not everything worked: %1").arg(problems.join(QStringLiteral("; ")));
    }
    m_doneText->setText(lines.join(QStringLiteral("\n\n")));
    setPhase(Phase::Done);
    m_playButton->setDefault(true);
    m_playButton->setFocus();
}

void YahuUpgradeDialog::reject()
{
    switch (m_phase) {
        case Phase::Download:
            m_upgrade->cancel();
            m_checkError = tr("Stopped. Nothing was changed.");
            setPhase(Phase::Choose);
            return;
        case Phase::Copy:
            m_status->setText(tr("Stopping…"));
            m_copyTask->abort();
            return;
        case Phase::Apply:
            return;  // over in a moment, and half of it would be worse than none
        case Phase::Done:
            accept();
            return;
        case Phase::Choose:
            break;
    }
    m_upgrade->cancel();
    QDialog::reject();
}

void YahuUpgradeDialog::loadIcon(const QString& url, QLabel* target)
{
    if (url.isEmpty()) {
        return;
    }
    const auto show = [target](const QPixmap& pm) {
        const qreal dpr = target->devicePixelRatioF();
        QPixmap scaled = pm.scaled(QSize(kIcon, kIcon) * dpr, Qt::KeepAspectRatio, Qt::SmoothTransformation);
        scaled.setDevicePixelRatio(dpr);
        target->setPixmap(scaled);
    };
    if (m_icons.contains(url)) {
        show(m_icons.value(url));
        return;
    }
    QNetworkRequest request{ QUrl(url) };
    request.setHeader(QNetworkRequest::UserAgentHeader, BuildConfig.USER_AGENT);
    request.setTransferTimeout(30000);
    auto* reply = APPLICATION->network()->get(request);
    QPointer<QLabel> guard(target);
    connect(reply, &QNetworkReply::finished, this, [this, reply, url, guard, show] {
        reply->deleteLater();
        QPixmap pm;
        if (reply->error() != QNetworkReply::NoError || !pm.loadFromData(reply->readAll())) {
            return;
        }
        m_icons.insert(url, pm);
        if (guard) {
            show(pm);
        }
    });
}
