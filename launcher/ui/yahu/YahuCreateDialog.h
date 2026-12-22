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

#include <QDialog>
#include <QList>
#include <QSet>
#include <QTemporaryDir>

#include <memory>

#include "BaseVersion.h"

class InstanceTask;
class QButtonGroup;
class QCheckBox;
class QComboBox;
class QLabel;
class QLineEdit;
class QPushButton;

// Making an instance, the easy way: a name, one click on a version, Yahu mods on or off, a settings profile. Nothing about
// Java, loaders or folders. Everything else (importing, modpacks, other mod loaders) is one click away under "More options",
// which opens the full dialog. Shown as a page inside the launcher (YahuSheetHost).
class YahuCreateDialog : public QDialog {
    Q_OBJECT
   public:
    explicit YahuCreateDialog(QWidget* parent = nullptr);

    // The task that makes the instance; the caller owns it. Null if nothing usable was chosen.
    InstanceTask* extractTask();
    // The settings profile the new instance should use (empty: its own settings).
    QString profile() const;
    // Fabric with the Yahu mods (they also need Fabric API, which the caller downloads).
    bool wantsYahuMods() const;
    // The player asked for the full dialog instead.
    bool wantsMoreOptions() const { return m_more; }
    // Where the picked mods (and Fabric API) were downloaded to before the page closed; empty if none. The caller copies the
    // files into the new instance's mods folder.
    QString modsDir() const;

    // Downloads Fabric API for this Minecraft version from Modrinth into the mods folder. Returns an error text, or an empty
    // string on success. Blocks (with a wait cursor) for the few seconds it takes.
    static QString installFabricApi(const QString& modsDir, const QString& minecraftVersion);

    // The newest build of a mod loader (by its metadata uid) that fits this Minecraft version, the recommended one first; null
    // if there is none. The loader's version list must be loaded.
    static BaseVersion::Ptr newestLoader(const QString& uid, const QString& minecraft);

   private:
    void loadVersions();
    void fillVersions();
    void choose(BaseVersion::Ptr version);
    void refreshProfiles(const QString& select = {});
    void updateState();
    // the chosen mod loader: "" (none), "fabric", "quilt", "forge", "neoforge"
    QString loader() const;
    // the newest build of the chosen loader that fits the chosen Minecraft version (null if none, or still loading)
    BaseVersion::Ptr loaderVersion() const;
    void watchLoader();
    void create();

    QLineEdit* m_name = nullptr;
    QButtonGroup* m_cards = nullptr;
    QList<QPushButton*> m_cardButtons;
    QComboBox* m_other = nullptr;
    QButtonGroup* m_loaders = nullptr;
    QCheckBox* m_yahu = nullptr;
    class YahuModPicker* m_picker = nullptr;
    std::unique_ptr<QTemporaryDir> m_modsDir;
    QString m_importFile;
    QLabel* m_yahuHint = nullptr;
    QComboBox* m_profile = nullptr;
    QPushButton* m_create = nullptr;
    QLabel* m_status = nullptr;

    QList<BaseVersion::Ptr> m_releases;
    BaseVersion::Ptr m_version;
    bool m_nameEdited = false;
    bool m_more = false;
    bool m_minecraftLoaded = false;
    QSet<QString> m_loadedLoaders;  // meta uids whose version lists are here
};
