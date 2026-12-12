package pro.verron.maven.attribution;

import java.io.IOException;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;

/** Creates the registry from the attributions currently present in Javadoc. */
@Mojo(name = "bootstrap", defaultPhase = LifecyclePhase.NONE, threadSafe = true)
public class BootstrapMojo extends AbstractAttributionMojo {

    @Override
    public void execute() throws MojoExecutionException {
        try {
            int count = AttributionEngine.bootstrap(resolveSourceDirectories(), registryPath());
            getLog().info("Wrote " + count + " attributions to " + registryPath());
        } catch (IOException e) {
            throw new MojoExecutionException("Cannot bootstrap attribution registry", e);
        }
    }
}
