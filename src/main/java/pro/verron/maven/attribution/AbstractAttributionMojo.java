package pro.verron.maven.attribution;

import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

/** Common configuration for attribution goals. */
public abstract class AbstractAttributionMojo extends AbstractMojo {

    @Parameter(defaultValue = "${project.basedir}", readonly = true, required = true)
    protected File projectBasedir;

    @Parameter(defaultValue = "${project.basedir}/attribution.xml")
    protected File registry;

    @Parameter
    protected File[] sourceDirectories;

    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    protected MavenProject project;

    protected Path registryPath() {
        return registry.toPath();
    }

    protected List<Path> resolveSourceDirectories() {
        if (sourceDirectories != null && sourceDirectories.length > 0) {
            return Arrays.stream(sourceDirectories).map(File::toPath).toList();
        }
        List<String> roots = project.getCompileSourceRoots();
        if (roots != null && !roots.isEmpty()) {
            return roots.stream().map(Path::of).toList();
        }
        return List.of(projectBasedir.toPath().resolve("src/main/java"));
    }
}
