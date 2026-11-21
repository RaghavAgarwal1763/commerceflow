package com.raghav.commerceflow.configserver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;

/** Creates isolated, committed Git history without modifying the project repository. */
final class GitConfigTestRepository {

    private GitConfigTestRepository() {
    }

    static void create(Path directory, boolean includeConfiguration) {
        try (Git git = Git.init().setDirectory(directory.toFile()).setInitialBranch("main").call()) {
            if (includeConfiguration) {
                Path source = Path.of("../../config-repository");
                Path target = Files.createDirectories(directory.resolve("config-repository"));
                for (String file : new String[] { "application.properties", "product-service.properties",
                        "product-service-dev.properties" }) {
                    Files.copy(source.resolve(file), target.resolve(file));
                }
            } else {
                Files.writeString(directory.resolve("README.md"), "Repository without configuration\n");
            }
            commit(git, "Initial configuration");

            if (includeConfiguration) {
                git.tag().setName("v1").setAnnotated(false).call();
                git.checkout().setCreateBranch(true).setName("release").call();
                Path product = directory.resolve("config-repository/product-service.properties");
                Files.writeString(product, Files.readString(product).replace("page-size=20", "page-size=50"));
                commit(git, "Release configuration");
                git.checkout().setName("main").call();
            }
        } catch (IOException | GitAPIException exception) {
            throw new IllegalStateException("Cannot prepare test Git repository", exception);
        }
    }

    private static void commit(Git git, String message) throws GitAPIException {
        git.add().addFilepattern(".").call();
        git.commit().setMessage(message)
                .setAuthor("Config Server Tests", "config-tests@example.invalid")
                .setCommitter("Config Server Tests", "config-tests@example.invalid").call();
    }
}
