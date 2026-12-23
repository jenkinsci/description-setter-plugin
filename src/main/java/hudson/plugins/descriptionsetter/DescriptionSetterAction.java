package hudson.plugins.descriptionsetter;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.EnvVars;
import hudson.model.EnvironmentContributingAction;
import hudson.model.Run;

public class DescriptionSetterAction implements EnvironmentContributingAction {

    private static final long serialVersionUID = 1L;
    private static final String ENVIRONMENT_VARIABLE = "DESCRIPTION_SETTER_DESCRIPTION";

    /** Linux limits one variable to 128 KiB, and no shell step starts beyond that. 32,000 characters always fit. */
    private static final int MAX_VARIABLE_LENGTH = 32_000;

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
        if (description.length() <= MAX_VARIABLE_LENGTH) {
            env.put(ENVIRONMENT_VARIABLE, description);
        } else {
            env.remove(ENVIRONMENT_VARIABLE);
        }
    }
}
