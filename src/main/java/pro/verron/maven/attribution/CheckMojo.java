package pro.verron.maven.attribution;

import java.io.IOException;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

/** Fails the build when Javadoc attributions drift from the registry. */
@Mojo(name = "check", defaultPhase = LifecyclePhase.VERIFY, threadSafe = true)
public class CheckMojo extends AbstractAttributionMojo {

    @Parameter(defaultValue = "true")
    private boolean failOnDrift;

    @Override
    public void execute() throws MojoExecutionException {
        try {
            AttributionRegistry registry = AttributionRegistry.read(registryPath());
            List<Difference> differences = AttributionEngine.check(resolveSourceDirectories(), registry);
            if (differences.isEmpty()) {
                getLog().info("Javadoc attributions match " + registryPath());
                return;
            }
            differences.forEach(difference -> getLog().error(difference.toString()));
            if (failOnDrift) {
                throw new MojoExecutionException("Javadoc attribution drift: " + differences.size() + " difference(s)");
            }
            getLog().warn("Javadoc attribution drift detected but failOnDrift is false");
        } catch (IOException e) {
            throw new MojoExecutionException("Cannot check Javadoc attributions", e);
        }
    }
}
