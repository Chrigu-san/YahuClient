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
#include <QDir>
#include <QFile>
#include <QTemporaryDir>
#include <QTest>

#include "minecraft/InstanceUpgrade.h"

using Mod = InstanceUpgrade::Mod;
using State = InstanceUpgrade::State;

class InstanceUpgradeTest : public QObject {
    Q_OBJECT

    static void write(const QString& path, const QByteArray& data)
    {
        QDir().mkpath(QFileInfo(path).path());
        QFile f(path);
        QVERIFY(f.open(QIODevice::WriteOnly));
        f.write(data);
    }
    static QByteArray read(const QString& path)
    {
        QFile f(path);
        return f.open(QIODevice::ReadOnly) ? f.readAll() : QByteArray("(missing)");
    }
    static Mod mod(const QString& file, State state, const QString& newFile = {})
    {
        Mod m;
        m.file = file;
        m.title = file;
        m.state = state;
        m.newFile = newFile;
        return m;
    }

   private slots:
    void fileNames()
    {
        QVERIFY(InstanceUpgrade::safeFileName("sodium-fabric-0.9.2+mc26.3.jar"));
        QVERIFY(!InstanceUpgrade::safeFileName("../evil.jar"));
        QVERIFY(!InstanceUpgrade::safeFileName("..\\evil.jar"));
        QVERIFY(!InstanceUpgrade::safeFileName("C:evil.jar"));
        QVERIFY(!InstanceUpgrade::safeFileName("evil.exe"));
        QVERIFY(!InstanceUpgrade::safeFileName(""));
    }

    void swapsFiles()
    {
        QTemporaryDir root;
        const QString mods = root.filePath("mods"), fresh = root.filePath("new"), backup = root.filePath("backup");
        write(mods + "/a-1.jar", "a1");
        write(mods + "/off-1.jar.disabled", "off1");
        write(mods + "/same.jar", "old build");
        write(mods + "/gone.jar", "gone");
        write(mods + "/kept.jar", "kept");
        write(mods + "/fits.jar", "fits");
        write(fresh + "/a-2.jar", "a2");
        write(fresh + "/off-2.jar", "off2");
        write(fresh + "/same.jar", "new build");
        write(fresh + "/dep.jar", "dep");
        auto kept = mod("kept.jar", State::Unknown);
        kept.keep = true;
        const QList<Mod> list = { mod("a-1.jar", State::Update, "a-2.jar"),
                                  mod("off-1.jar.disabled", State::Update, "off-2.jar"),
                                  mod("same.jar", State::Update, "same.jar"),
                                  mod({}, State::Added, "dep.jar"),
                                  mod("gone.jar", State::Missing),
                                  kept,
                                  mod("fits.jar", State::Fits) };
        QCOMPARE(InstanceUpgrade::apply(list, mods, fresh, backup, false), QStringList());
        QCOMPARE(QDir(mods).entryList(QDir::Files, QDir::Name),
                 QStringList({ "a-2.jar", "dep.jar", "fits.jar", "gone.jar.disabled", "kept.jar", "off-2.jar.disabled", "same.jar" }));
        QCOMPARE(read(mods + "/same.jar"), QByteArray("new build"));
        QCOMPARE(read(backup + "/same.jar"), QByteArray("old build"));
        QCOMPARE(read(backup + "/a-1.jar"), QByteArray("a1"));
    }

    void missingDownloadKeepsTheOldFile()
    {
        QTemporaryDir root;
        const QString mods = root.filePath("mods");
        write(mods + "/a-1.jar", "a1");
        QCOMPARE(InstanceUpgrade::apply({ mod("a-1.jar", State::Update, "a-2.jar") }, mods, root.filePath("new"), {}, false).size(), 1);
        QCOMPARE(QDir(mods).entryList(QDir::Files), QStringList({ "a-1.jar" }));
    }

    void sameVersionTurnsNothingOff()
    {
        QTemporaryDir root;
        const QString mods = root.filePath("mods");
        write(mods + "/own.jar", "own");
        QCOMPARE(InstanceUpgrade::apply({ mod("own.jar", State::Unknown) }, mods, root.filePath("new"), {}, true), QStringList());
        QCOMPARE(QDir(mods).entryList(QDir::Files), QStringList({ "own.jar" }));
    }
};

QTEST_GUILESS_MAIN(InstanceUpgradeTest)

#include "InstanceUpgrade_test.moc"
