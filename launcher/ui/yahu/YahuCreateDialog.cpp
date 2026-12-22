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
#include "YahuCreateDialog.h"

#include <QButtonGroup>
#include <QCheckBox>
#include <QComboBox>
#include <QGridLayout>
#include <QHBoxLayout>
#include <QLabel>
#include <QLineEdit>
#include <QPushButton>
#include <QScrollArea>
#include <QVBoxLayout>

#include <QApplication>
#include <QDir>
#include <QEventLoop>
#include <QFileDialog>
#include <QFileInfo>
#include <QFile>
#include <QJsonArray>
#include <QJsonDocument>
#include <QJsonObject>
#include <QNetworkAccessManager>
#include <QNetworkReply>
#include <QScopeGuard>
#include <QTimer>
#include <QUrlQuery>

#include <algorithm>
#include <iterator>

#include "BuildConfig.h"

#include "Application.h"
#include "InstanceImportTask.h"
#include "meta/Index.h"
#include "meta/Version.h"
#include "meta/VersionList.h"
#include "minecraft/SettingsProfiles.h"
#include "minecraft/VanillaInstanceCreationTask.h"
#include "minecraft/YahuMods.h"
#include "ui/dialogs/SettingsProfilesDialog.h"

#include "YahuModPicker.h"
#include "YahuStyle.h"

using namespace YahuStyle;

namespace {
const QString kMinecraft = QStringLiteral("net.minecraft");
// the mod loaders on offer: their name in mod searches, on the button, and their uid in the launcher's metadata
struct Loader {
    const char* id;
    const char* label;
    const char* uid;
};
constexpr Loader kLoaders[] = { { "", "None", "" },
                                { "fabric", "Fabric", "net.fabricmc.fabric-loader" },
                                { "quilt", "Quilt", "org.quiltmc.quilt-loader" },
                                { "forge", "Forge", "net.minecraftforge" },
                                { "neoforge", "NeoForge", "net.neoforged" } };
constexpr int kDefaultLoader = 1;  // Fabric: the Yahu mods and most mods run on it
constexpr int kCards = 4;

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
}  // namespace

YahuCreateDialog::YahuCreateDialog(QWidget* parent) : QDialog(parent)
{
    setWindowTitle(tr("New instance"));
    setMinimumSize(900, 620);  // big enough to always open as a page

    const QColor a = accent;
    // with Fluid Glass the version cards come from the app's glass stylesheet; only their shape is set here
    const QString choice = fluid ? QStringLiteral("QPushButton#yahuChoice { text-align: left; padding: 14px 18px; font-weight: 600; }")
                                 : QStringLiteral(
                                       "QPushButton#yahuChoice { text-align: left; padding: 14px 18px; border-radius: 16px; font-weight: 600;"
                                       " background: rgba(255,255,255,0.05); border: 1px solid rgba(255,255,255,0.10); }"
                                       "QPushButton#yahuChoice:hover { background: rgba(255,255,255,0.10); }"
                                       "QPushButton#yahuChoice:checked { background: rgba(%1,%2,%3,0.22); border: 2px solid rgb(%1,%2,%3); }")
                                       .arg(a.red())
                                       .arg(a.green())
                                       .arg(a.blue());
    setStyleSheet(choice + QStringLiteral(
                      "QLineEdit#yahuName { font-size: 17px; padding: 12px 14px; border-radius: 12px; }"
                      "QPushButton#yahuCreate { padding: 12px 34px; border-radius: 12px; font-size: 15px; }"
                      "QPushButton#yahuMore { background: transparent; border: none; color: %1; padding: 8px 4px; }"
                      "QPushButton#yahuMore:hover { color: %2; }"
                      "QPushButton#yahuAdd { padding: 6px 10px; border-radius: 10px; }"
                      "QPushButton#yahuLoader { padding: 8px 16px; border-radius: 12px; }"
                      "QPushButton#yahuLoader:checked, QPushButton#yahuAdd:checked { background: rgba(139,92,246,0.45);"
                      " border: 1px solid rgba(196,181,253,0.45); }"
                      "QPushButton#yahuAdd:checked { background: rgba(139,92,246,0.45); border: 1px solid rgba(196,181,253,0.45); }")
                      .arg(muted.name(), text.name()));

    auto* outer = new QVBoxLayout(this);
    outer->setContentsMargins(0, 0, 0, 0);
    auto* scroll = new QScrollArea(this);
    scroll->setWidgetResizable(true);
    scroll->setFrameShape(QFrame::NoFrame);
    scroll->setStyleSheet(QStringLiteral("QScrollArea, QScrollArea > QWidget > QWidget { background: transparent; }"));
    outer->addWidget(scroll, 1);

    auto* body = new QWidget(scroll);
    scroll->setWidget(body);
    auto* center = new QHBoxLayout(body);
    center->addStretch(1);
    auto* column = new QWidget(body);
    column->setMaximumWidth(680);
    column->setMinimumWidth(520);
    center->addWidget(column, 4);
    center->addStretch(1);

    auto* col = new QVBoxLayout(column);
    col->setContentsMargins(0, 8, 0, 8);
    col->setSpacing(10);

    // 1. name
    col->addWidget(heading(tr("Name"), column));
    m_name = new QLineEdit(column);
    m_name->setObjectName(QStringLiteral("yahuName"));
    m_name->setPlaceholderText(tr("My world"));
    connect(m_name, &QLineEdit::textEdited, this, [this] {
        m_nameEdited = !m_name->text().trimmed().isEmpty();
        updateState();
    });
    col->addWidget(m_name);
    col->addSpacing(14);

    // 2. version: the newest releases as big cards, every other release in a list
    col->addWidget(heading(tr("Minecraft version"), column));
    auto* grid = new QGridLayout;
    grid->setSpacing(10);
    m_cards = new QButtonGroup(this);
    m_cards->setExclusive(true);
    for (int i = 0; i < kCards; ++i) {
        auto* card = new QPushButton(column);
        card->setObjectName(QStringLiteral("yahuChoice"));
        card->setCheckable(true);
        card->setCursor(Qt::PointingHandCursor);
        card->setMinimumHeight(68);
        card->hide();
        m_cards->addButton(card, i);
        m_cardButtons << card;
        grid->addWidget(card, i / 2, i % 2);
    }
    connect(m_cards, &QButtonGroup::idClicked, this, [this](int id) {
        if (id >= 0 && id < m_releases.size()) {
            choose(m_releases[id]);
        }
    });
    col->addLayout(grid);
    auto* otherRow = new QHBoxLayout;
    otherRow->addWidget(hint(tr("Another version:"), column));
    m_other = new QComboBox(column);
    m_other->setMinimumWidth(220);
    connect(m_other, &QComboBox::activated, this, [this](int index) {
        const int release = m_other->itemData(index).toInt();
        if (release >= 0 && release < m_releases.size()) {
            choose(m_releases[release]);
        }
    });
    otherRow->addWidget(m_other);
    otherRow->addStretch(1);
    col->addLayout(otherRow);
    col->addSpacing(14);

    // 3. mod loader: one click, the newest build for the version is picked automatically
    col->addWidget(heading(tr("Mod loader"), column));
    {
        auto* row = new QHBoxLayout;
        row->setSpacing(8);
        m_loaders = new QButtonGroup(this);
        m_loaders->setExclusive(true);
        for (int i = 0; i < int(std::size(kLoaders)); ++i) {
            auto* b = new QPushButton(tr(kLoaders[i].label), column);
            b->setObjectName(QStringLiteral("yahuLoader"));
            b->setCheckable(true);
            b->setChecked(i == kDefaultLoader);
            b->setCursor(Qt::PointingHandCursor);
            m_loaders->addButton(b, i);
            row->addWidget(b);
        }
        row->addStretch(1);
        connect(m_loaders, &QButtonGroup::idClicked, this, [this] {
            watchLoader();
            if (m_version) {
                m_picker->setTarget(m_version->descriptor(), loader());
            }
            updateState();
        });
        col->addLayout(row);
    }
    col->addSpacing(14);

    // 4. Yahu mods
    col->addWidget(heading(tr("Yahu mods"), column));
    m_yahu = new QCheckBox(tr("Turn on Yahu mods: HUD, zoom, freelook, fullbright and the Yahu menu (Right Shift)"), column);
    m_yahu->setChecked(true);
    connect(m_yahu, &QCheckBox::toggled, this, &YahuCreateDialog::updateState);
    col->addWidget(m_yahu);
    m_yahuHint = hint(QString(), column);
    col->addWidget(m_yahuHint);
    col->addSpacing(14);

    // 3b. any other mod, found and added right here
    col->addWidget(heading(tr("Mods"), column));
    col->addWidget(hint(tr("Add any mod with one click. Only mods made for this version show up, and what they need comes along."), column));
    m_picker = new YahuModPicker(column);
    connect(m_picker, &YahuModPicker::picksChanged, this, &YahuCreateDialog::updateState);
    connect(m_picker, &YahuModPicker::progress, this, [this](const QString& text) { m_status->setText(text); });
    connect(m_picker, &YahuModPicker::finished, this, [this](const QString& error) {
        if (error.isEmpty()) {
            accept();
            return;
        }
        m_modsDir.reset();
        m_status->setText(error);
        m_create->setEnabled(true);
        m_create->setText(tr("Create"));
    });
    col->addWidget(m_picker);
    col->addSpacing(14);

    // 4. settings profile
    col->addWidget(heading(tr("Settings"), column));
    col->addWidget(hint(tr("Use a settings profile to keep the same keybinds, video settings and Yahu mod setup in every instance."),
                        column));
    auto* profileRow = new QHBoxLayout;
    m_profile = new QComboBox(column);
    m_profile->setMinimumWidth(280);
    profileRow->addWidget(m_profile, 1);
    auto* manage = new QPushButton(tr("Profiles…"), column);
    manage->setCursor(Qt::PointingHandCursor);
    connect(manage, &QPushButton::clicked, this, [this] {
        const QString current = m_profile->currentData().toString();
        SettingsProfilesDialog(this).exec();
        refreshProfiles(current);
    });
    profileRow->addWidget(manage);
    col->addLayout(profileRow);
    col->addStretch(1);

    // footer: the rest of the options, then the one big button
    auto* footer = new QHBoxLayout;
    footer->setContentsMargins(24, 8, 24, 4);
    auto* import = new QPushButton(tr("Import a modpack file…"), this);
    import->setObjectName(QStringLiteral("yahuMore"));
    import->setCursor(Qt::PointingHandCursor);
    connect(import, &QPushButton::clicked, this, [this] {
        const QString file = QFileDialog::getOpenFileName(this, tr("Import a modpack"), QString(),
                                                          tr("Modpacks (*.zip *.mrpack);;All files (*)"));
        if (!file.isEmpty()) {
            m_importFile = file;
            accept();
        }
    });
    footer->addWidget(import);
    auto* more = new QPushButton(tr("More options…"), this);
    more->setObjectName(QStringLiteral("yahuMore"));
    more->setCursor(Qt::PointingHandCursor);
    connect(more, &QPushButton::clicked, this, [this] {
        m_more = true;
        reject();
    });
    footer->addWidget(more);
    footer->addStretch(1);
    m_status = hint(QString(), this);
    footer->addWidget(m_status);
    m_create = new QPushButton(tr("Create"), this);
    m_create->setObjectName(QStringLiteral("yahuCreate"));
    m_create->setDefault(true);
    m_create->setCursor(Qt::PointingHandCursor);
    connect(m_create, &QPushButton::clicked, this, &YahuCreateDialog::create);
    footer->addWidget(m_create);
    outer->addLayout(footer);

    refreshProfiles();
    loadVersions();
    updateState();
}

void YahuCreateDialog::loadVersions()
{
    const auto watch = [this](const QString& uid, bool* loaded) {
        auto list = APPLICATION->metadataIndex()->get(uid);
        if (list->isLoaded()) {
            *loaded = true;
            return;
        }
        auto task = list->getLoadTask();
        connect(task.get(), &Task::finished, this, [this, list, loaded] {
            *loaded = list->isLoaded();
            fillVersions();
            updateState();
        });
        if (!task->isRunning()) {
            task->start();
        }
    };
    watch(kMinecraft, &m_minecraftLoaded);
    watchLoader();
    fillVersions();
}

void YahuCreateDialog::watchLoader()
{
    const QString uid = QString::fromLatin1(kLoaders[qMax(0, m_loaders->checkedId())].uid);
    if (uid.isEmpty() || m_loadedLoaders.contains(uid)) {
        return;
    }
    auto list = APPLICATION->metadataIndex()->get(uid);
    if (list->isLoaded()) {
        m_loadedLoaders << uid;
        return;
    }
    auto task = list->getLoadTask();
    connect(task.get(), &Task::finished, this, [this, list, uid] {
        if (list->isLoaded()) {
            m_loadedLoaders << uid;
        }
        updateState();
    });
    if (!task->isRunning()) {
        task->start();
    }
}

QString YahuCreateDialog::loader() const
{
    return QString::fromLatin1(kLoaders[qMax(0, m_loaders->checkedId())].id);
}

BaseVersion::Ptr YahuCreateDialog::loaderVersion() const
{
    const QString uid = QString::fromLatin1(kLoaders[qMax(0, m_loaders->checkedId())].uid);
    if (uid.isEmpty() || !m_version || !m_loadedLoaders.contains(uid)) {
        return {};
    }
    return newestLoader(uid, m_version->descriptor());
}

BaseVersion::Ptr YahuCreateDialog::newestLoader(const QString& uid, const QString& minecraft)
{
    // a loader build fits when it does not pin Minecraft (Fabric, Quilt) or pins exactly this version (Forge, NeoForge);
    // the recommended one wins, otherwise the newest
    auto list = APPLICATION->metadataIndex()->get(uid);
    BaseVersion::Ptr newest;
    for (int i = 0; i < list->count(); ++i) {
        auto v = std::dynamic_pointer_cast<Meta::Version>(list->at(i));
        if (!v) {
            continue;
        }
        bool fits = true;
        for (const auto& req : v->requiredSet()) {
            if (req.uid == kMinecraft && !req.equalsVersion.isEmpty()) {
                fits = req.equalsVersion == minecraft;
            }
        }
        if (!fits) {
            continue;
        }
        if (v->isRecommended()) {
            return v;
        }
        if (!newest) {
            newest = v;
        }
    }
    return newest;
}

void YahuCreateDialog::fillVersions()
{
    if (!m_minecraftLoaded || !m_releases.isEmpty()) {
        return;
    }
    auto list = APPLICATION->metadataIndex()->get(kMinecraft);
    QList<Meta::Version::Ptr> releases;
    for (int i = 0; i < list->count(); ++i) {
        auto v = std::dynamic_pointer_cast<Meta::Version>(list->at(i));
        if (v && v->type() == QStringLiteral("release")) {
            releases << v;
        }
    }
    std::sort(releases.begin(), releases.end(), [](const auto& a, const auto& b) { return a->rawTime() > b->rawTime(); });
    for (const auto& v : releases) {
        m_releases << v;
    }

    // the cards: the version the Yahu mods are made for first, then the newest releases
    int yahu = -1;
    for (int i = 0; i < m_releases.size(); ++i) {
        if (m_releases[i]->descriptor() == YahuMods::kMinecraftPrefix) {
            yahu = i;
            break;
        }
    }
    QList<int> order;
    if (yahu >= 0) {
        order << yahu;
    }
    for (int i = 0; i < m_releases.size() && order.size() < kCards; ++i) {
        if (i != yahu) {
            order << i;
        }
    }
    // the buttons keep their position; the id of each is the index into m_releases
    for (int c = 0; c < kCards; ++c) {
        auto* card = m_cardButtons[c];
        m_cards->setId(card, c < order.size() ? order[c] : -2 - c);
        if (c >= order.size()) {
            card->hide();
            continue;
        }
        const auto& v = m_releases[order[c]];
        QString sub = order[c] == yahu ? tr("Yahu mods ready") : (order[c] == 0 ? tr("Newest") : tr("Release"));
        card->setText(QStringLiteral("%1\n%2").arg(v->descriptor(), sub));
        card->show();
    }
    m_other->clear();
    m_other->addItem(tr("Pick from all releases"), -1);
    for (int i = 0; i < m_releases.size(); ++i) {
        m_other->addItem(m_releases[i]->descriptor(), i);
    }
    if (!order.isEmpty()) {
        m_cardButtons.first()->setChecked(true);
        choose(m_releases[order.first()]);
    }
}

void YahuCreateDialog::choose(BaseVersion::Ptr version)
{
    m_version = version;
    // a version picked from the list un-highlights the cards, unless it is one of them
    bool onCard = false;
    for (auto* card : m_cardButtons) {
        const int id = m_cards->id(card);
        if (card->isVisible() && id >= 0 && id < m_releases.size() && m_releases[id] == version) {
            card->setChecked(true);
            onCard = true;
        }
    }
    if (!onCard) {
        m_cards->setExclusive(false);
        for (auto* card : m_cardButtons) {
            card->setChecked(false);
        }
        m_cards->setExclusive(true);
    } else {
        m_other->setCurrentIndex(0);
    }
    if (!m_nameEdited) {
        m_name->setText(tr("Minecraft %1").arg(version->descriptor()));
    }
    m_picker->setTarget(version->descriptor(), loader());
    updateState();
}

void YahuCreateDialog::refreshProfiles(const QString& select)
{
    m_profile->clear();
    m_profile->addItem(tr("Own settings (no profile)"), QString());
    for (const QString& name : SettingsProfiles::names()) {
        m_profile->addItem(name, name);
    }
    // the profile picked last time is most likely the one you want again
    const QString wanted = select.isEmpty() ? APPLICATION->settings()->get(QStringLiteral("YahuLastProfile")).toString() : select;
    const int index = m_profile->findData(wanted);
    m_profile->setCurrentIndex(index >= 0 ? index : 0);
}

bool YahuCreateDialog::wantsYahuMods() const
{
    return m_importFile.isEmpty() && m_yahu->isEnabled() && m_yahu->isChecked() && loader() == QLatin1String("fabric");
}

QString YahuCreateDialog::modsDir() const
{
    return m_modsDir ? m_modsDir->path() : QString();
}

void YahuCreateDialog::create()
{
    const bool fabricApi = loader() == QLatin1String("fabric") || loader() == QLatin1String("quilt");
    if (loader().isEmpty() || (!wantsYahuMods() && m_picker->picks().isEmpty())) {
        accept();
        return;
    }
    // the mods come down while the page stays open, so a mod without a build for this version can still be removed
    m_modsDir = std::make_unique<QTemporaryDir>();
    if (!m_modsDir->isValid()) {
        m_modsDir.reset();
        accept();
        return;
    }
    m_create->setEnabled(false);
    m_create->setText(tr("Downloading…"));
    m_picker->download(m_modsDir->path(), fabricApi);
}

QString YahuCreateDialog::profile() const
{
    return m_profile->currentData().toString();
}

void YahuCreateDialog::updateState()
{
    const bool yahuVersion = m_version && (m_version->descriptor() == YahuMods::kMinecraftPrefix ||
                                           m_version->descriptor().startsWith(YahuMods::kMinecraftPrefix + QLatin1Char('.')));
    const bool fabric = loader() == QLatin1String("fabric");
    m_yahu->setEnabled(yahuVersion && fabric);
    m_yahuHint->setText(!yahuVersion ? tr("Yahu mods are made for Minecraft %1. Pick that version to use them.").arg(YahuMods::kMinecraftPrefix)
                        : !fabric    ? tr("Yahu mods run on Fabric. Pick Fabric above to use them.")
                                     : tr("Fabric API is installed for you."));

    const QString uid = QString::fromLatin1(kLoaders[qMax(0, m_loaders->checkedId())].uid);
    QString status;
    if (!m_minecraftLoaded) {
        status = tr("Loading versions…");
    } else if (!uid.isEmpty() && !m_loadedLoaders.contains(uid)) {
        status = tr("Loading %1…").arg(m_loaders->checkedButton()->text());
    } else if (!uid.isEmpty() && m_version && !loaderVersion()) {
        status = tr("%1 has no build for Minecraft %2 yet.").arg(m_loaders->checkedButton()->text(), m_version->descriptor());
    }
    m_status->setText(status);
    m_create->setEnabled(m_version && status.isEmpty() && !m_name->text().trimmed().isEmpty());
}

InstanceTask* YahuCreateDialog::extractTask()
{
    if (!m_version) {
        return nullptr;
    }
    if (!m_importFile.isEmpty()) {
        auto* task = new InstanceImportTask(QUrl::fromLocalFile(m_importFile), true, parentWidget());
        task->setName(QFileInfo(m_importFile).completeBaseName());
        task->setIcon(QStringLiteral("default"));
        return task;
    }
    InstanceTask* task = nullptr;
    const QString uid = QString::fromLatin1(kLoaders[qMax(0, m_loaders->checkedId())].uid);
    const BaseVersion::Ptr loaderBuild = loaderVersion();
    if (!uid.isEmpty() && loaderBuild) {
        task = new VanillaCreationTask(m_version, uid, loaderBuild);
    } else {
        task = new VanillaCreationTask(m_version);
    }
    task->setName(m_name->text().trimmed());
    task->setIcon(QStringLiteral("default"));
    return task;
}

namespace {
// GET with the launcher's user agent, waiting at most `seconds`; empty on any failure
QByteArray fetch(const QUrl& url, int seconds)
{
    QNetworkRequest request(url);
    request.setHeader(QNetworkRequest::UserAgentHeader, BuildConfig.USER_AGENT);
    request.setAttribute(QNetworkRequest::RedirectPolicyAttribute, QNetworkRequest::NoLessSafeRedirectPolicy);
    QNetworkReply* reply = APPLICATION->network()->get(request);
    QEventLoop loop;
    QObject::connect(reply, &QNetworkReply::finished, &loop, &QEventLoop::quit);
    QTimer::singleShot(seconds * 1000, &loop, &QEventLoop::quit);
    loop.exec();
    QByteArray data;
    if (reply->isFinished() && reply->error() == QNetworkReply::NoError) {
        data = reply->readAll();
    } else {
        reply->abort();
    }
    reply->deleteLater();
    return data;
}
}  // namespace

QString YahuCreateDialog::installFabricApi(const QString& modsDir, const QString& minecraftVersion)
{
    QUrl url(QStringLiteral("https://api.modrinth.com/v2/project/fabric-api/version"));
    QUrlQuery query;
    query.addQueryItem(QStringLiteral("loaders"), QStringLiteral("[\"fabric\"]"));
    query.addQueryItem(QStringLiteral("game_versions"), QStringLiteral("[\"%1\"]").arg(minecraftVersion));
    url.setQuery(query);

    QApplication::setOverrideCursor(Qt::WaitCursor);
    const auto restore = qScopeGuard([] { QApplication::restoreOverrideCursor(); });
    const QJsonArray versions = QJsonDocument::fromJson(fetch(url, 20)).array();
    if (versions.isEmpty()) {
        return tr("Could not find Fabric API for Minecraft %1 on Modrinth.").arg(minecraftVersion);
    }
    QJsonObject file;
    for (const auto& f : versions.first().toObject().value(QStringLiteral("files")).toArray()) {
        if (file.isEmpty() || f.toObject().value(QStringLiteral("primary")).toBool()) {
            file = f.toObject();
        }
    }
    const QString name = file.value(QStringLiteral("filename")).toString();
    if (name.isEmpty() || name.contains(QLatin1Char('/')) || name.contains(QLatin1Char('\\'))) {
        return tr("Modrinth sent no usable Fabric API file.");
    }
    const QByteArray jar = fetch(QUrl(file.value(QStringLiteral("url")).toString()), 120);
    if (jar.isEmpty()) {
        return tr("Downloading Fabric API failed.");
    }
    QDir().mkpath(modsDir);
    QFile out(QDir(modsDir).filePath(name));
    if (!out.open(QIODevice::WriteOnly) || out.write(jar) != jar.size()) {
        return tr("Could not save Fabric API in %1.").arg(modsDir);
    }
    return {};
}
