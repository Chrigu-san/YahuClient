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

#include "YahuInstanceInfo.h"

#include <QDir>
#include <QFile>
#include <QFileInfo>
#include <QHash>
#include <QJsonArray>
#include <QJsonDocument>
#include <QJsonObject>

#include "minecraft/MinecraftInstance.h"

QString YahuInstanceInfo::line() const
{
    if (minecraft.isEmpty()) {
        return loader;
    }
    return loader.isEmpty() ? minecraft : minecraft + QStringLiteral(" · ") + loader;
}

YahuInstanceInfo YahuInstanceInfo::of(const BaseInstance* instance)
{
    struct Entry {
        qint64 stamp = 0;
        YahuInstanceInfo info;
    };
    static QHash<QString, Entry> cache;
    if (!instance) {
        return {};
    }
    const QString path = QDir(instance->instanceRoot()).filePath(QStringLiteral("mmc-pack.json"));
    const qint64 stamp = QFileInfo(path).lastModified().toMSecsSinceEpoch();
    Entry& entry = cache[path];
    if (entry.stamp == stamp) {
        return entry.info;
    }
    entry.stamp = stamp;
    entry.info = {};
    QFile file(path);
    if (file.open(QIODevice::ReadOnly)) {
        static const QHash<QString, QString> loaders = { { QStringLiteral("net.fabricmc.fabric-loader"), QStringLiteral("Fabric") },
                                                         { QStringLiteral("org.quiltmc.quilt-loader"), QStringLiteral("Quilt") },
                                                         { QStringLiteral("net.minecraftforge"), QStringLiteral("Forge") },
                                                         { QStringLiteral("net.neoforged"), QStringLiteral("NeoForge") } };
        for (const auto& c : QJsonDocument::fromJson(file.readAll()).object().value(QStringLiteral("components")).toArray()) {
            const auto o = c.toObject();
            const QString uid = o.value(QStringLiteral("uid")).toString();
            if (uid == QLatin1String("net.minecraft")) {
                entry.info.minecraft = o.value(QStringLiteral("version")).toString();
            } else if (loaders.contains(uid)) {
                entry.info.loader = loaders.value(uid);
            }
        }
    }
    return entry.info;
}

int YahuInstanceInfo::countMods(const BaseInstance* instance)
{
    const auto* mc = dynamic_cast<const MinecraftInstance*>(instance);
    return mc ? int(QDir(mc->modsRoot()).entryList({ QStringLiteral("*.jar") }, QDir::Files).size()) : 0;
}
