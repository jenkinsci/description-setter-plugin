package hudson.plugins.descriptionsetter;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.EnvVars;
import hudson.model.EnvironmentContributingAction;
import hudson.model.Run;

public class DescriptionSetterAction implements EnvironmentContributingAction {

    private static final long serialVersionUID = 1L;
    private static final String ENVIRONMENT_VARIABLE = "DESCRIPTION_SETTER_DESCRIPTION";
    private final String description;

    public DescriptionSetterAction(String description) {
        this.description = description;
    }

    public String getDisplayName() {
        return "Description";
    }

    public String getIconFileName() {
        return null;
    }

    public String getUrlName() {
        return "description";
    }

    public String getDescription() {
        return description;
    }

    @Override
    public void buildEnvironment(@NonNull Run<?, ?> run, @NonNull EnvVars env) {
        env.put(ENVIRONMENT_VARIABLE, description);
    }
}
