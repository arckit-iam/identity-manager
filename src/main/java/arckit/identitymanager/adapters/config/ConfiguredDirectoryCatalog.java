// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import arckit.identitymanager.domain.model.Directory;
import arckit.identitymanager.domain.port.DirectoryCatalog;

/**
 * Catalogue construit au démarrage : un identifiant invalide ou en double empêche le démarrage. L'annuaire par défaut
 * ({@code arc.publisher.target-system}) est ajouté s'il n'est pas déclaré, et placé en tête.
 */
@Component
@EnableConfigurationProperties(DirectoryProperties.class)
public class ConfiguredDirectoryCatalog implements DirectoryCatalog {

    private final List<Directory> directories;
    private final Directory defaultDirectory;

    @Autowired
    public ConfiguredDirectoryCatalog(DirectoryProperties properties,
            @Value("${arc.publisher.target-system}") String defaultTarget) {
        List<Directory> declared = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (DirectoryProperties.Target target : properties.getTargets()) {
            Directory directory = new Directory(target.getId(), target.getLabel(), target.getType());
            if (!ids.add(directory.id())) {
                throw new IllegalArgumentException("Duplicate directory: " + directory.id());
            }
            declared.add(directory);
        }
        this.defaultDirectory = declared.stream().filter(d -> d.id().equals(defaultTarget)).findFirst()
                .orElseGet(() -> new Directory(defaultTarget, null, null));
        List<Directory> all = new ArrayList<>();
        all.add(defaultDirectory);
        declared.stream().filter(d -> !d.id().equals(defaultTarget)).forEach(all::add);
        this.directories = List.copyOf(all);
    }

    @Override
    public List<Directory> findAll() {
        return directories;
    }

    @Override
    public Directory defaultDirectory() {
        return defaultDirectory;
    }
}
