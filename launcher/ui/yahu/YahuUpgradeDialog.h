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
#include <QHash>
#include <QPixmap>
#include <QPointer>
#include <QTemporaryDir>

#include <memory>

#include "BaseVersion.h"
#include "QObjectPtr.h"

class InstanceUpgrade;
class MinecraftInstance;
class QButtonGroup;
class QCheckBox;
class QComboBox;
class QLabel;
class QLineEdit;
class QProgressBar;
class QPushButton;
class QStackedWidget;
class QVBoxLayout;
class Task;

// Bringing an instance to another Minecraft version, or just its mods to their newest builds, on one page: pick the version,
// see for every mod what will happen, press Update. By default a new version goes into a copy, so the old instance and its
// worlds stay playable. Everything runs right here on the page, with one progress bar and a summary at the end.
class YahuUpgradeDialog : public QDialog {
    Q_OBJECT
   public:
    explicit YahuUpgradeDialog(MinecraftInstance* instance, QWidget* parent = nullptr);
    ~YahuUpgradeDialog() override;

    // The instance that was updated or made (empty if nothing happened), and whether the player wants to start it now.
    QString resultId() const { return m_resultId; }
    bool wantsPlay() const { return m_play; }

    void reject() override;

   private:
    enum class Phase { Choose, Download, Copy, Apply, Done };

    QWidget* buildChoose();
    QWidget* buildDone();
    void loadLists();
    void fillVersions();
    void choose(const QString& version);
    void recheck();
    void rebuildList();
    void updateState();
    void setPhase(Phase phase);
    void showProgress(const QString& text, qint64 done, qint64 total);
    void start();
    void copyInstance();
    void applyTo(MinecraftInstance* target);
    void finish(MinecraftInstance* target, const QStringList& problems);
    void loadIcon(const QString& url, QLabel* target);
    bool sameVersion() const;
    BaseVersion::Ptr loaderBuild() const;

    QPointer<MinecraftInstance> m_instance;
    InstanceUpgrade* m_upgrade;
    QString m_loaderUid, m_loader;  // "net.fabricmc.fabric-loader" and "fabric"; empty: no mods
    QString m_from, m_to;

    QStackedWidget* m_pages = nullptr;
    QWidget* m_inputs = nullptr;
    QButtonGroup* m_cards = nullptr;
    QList<QPushButton*> m_cardButtons;
    QStringList m_cardVersions;
    QComboBox* m_other = nullptr;
    QCheckBox* m_copy = nullptr;
    QLineEdit* m_name = nullptr;
    QLabel* m_summary = nullptr;
    QVBoxLayout* m_rows = nullptr;
    QWidget* m_list = nullptr;
    QLabel* m_status = nullptr;
    QProgressBar* m_bar = nullptr;
    QPushButton* m_go = nullptr;
    QPushButton* m_retry = nullptr;

    QLabel* m_doneTitle = nullptr;
    QLabel* m_doneText = nullptr;
    QPushButton* m_playButton = nullptr;
    QPushButton* m_doneButton = nullptr;

    Phase m_phase = Phase::Choose;
    bool m_checking = false;
    bool m_versionsReady = false;
    bool m_loaderReady = false;
    bool m_nameEdited = false;
    bool m_play = false;
    QString m_checkError;
    QString m_resultId;
    std::unique_ptr<QTemporaryDir> m_temp;
    unique_qobject_ptr<Task> m_copyTask;
    QHash<QString, QPixmap> m_icons;
};
