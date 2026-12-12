package pro.verron.maven.attribution;

import java.io.IOException;
import java.util.List;
import java.nio.file.Path;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;

/** Rewrites Javadoc attributions to match the registry. */
@Mojo(name = "apply", defaultPhase = LifecyclePhase.NONE, threadSafe = true)
public class ApplyMojo extends AbstractAttributionMojo {

    @Override
    public void execute() throws MojoExecutionException {
        try {
            AttributionRegistry registry = AttributionRegistry.read(registryPath());
            List<Path> changed = AttributionEngine.apply(resolveSourceDirectories(), registry);
            getLog().info("Updated attribution Javadoc in " + changed.size() + " file(s)");
        } catch (IOException e) {
            throw new MojoExecutionException("Cannot apply Javadoc attributions", e);
        }
    }
}
