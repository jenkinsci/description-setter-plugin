package hudson.plugins.descriptionsetter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import hudson.Functions;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.ParametersAction;
import hudson.model.ParametersDefinitionProperty;
import hudson.model.StringParameterDefinition;
import hudson.tasks.BatchFile;
import hudson.tasks.Shell;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.CaptureEnvironmentBuilder;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class DescriptionSetterEnvironmentTest {

    private static final String VARIABLE = "DESCRIPTION_SETTER_DESCRIPTION";

    private JenkinsRule j;
    private FreeStyleProject project;

    @BeforeEach
    void setUp(JenkinsRule rule) throws Exception {
        j = rule;
        project = j.createFreeStyleProject();
    }

    @Test
    void laterStepsSeeTheDescription() throws Exception {
        CaptureEnvironmentBuilder environment = new CaptureEnvironmentBuilder();
        project.getBuildersList().add(new DescriptionSetterBuilder(null, "first", false));
        project.getBuildersList().add(new DescriptionSetterBuilder(null, "second", true));
        project.getBuildersList().add(environment);

        FreeStyleBuild build = j.buildAndAssertSuccess(project);

        assertEquals("first second", build.getDescription());
        assertEquals("second", environment.getEnvVars().get(VARIABLE));
    }

    @Test
    void veryLongDescriptionDoesNotBreakLaterSteps() throws Exception {
        CaptureEnvironmentBuilder environment = new CaptureEnvironmentBuilder();
        project.getBuildersList().add(new DescriptionSetterBuilder(null, "first", false));
        project.getBuildersList().add(new DescriptionSetterBuilder(null, "x".repeat(200_000), false));
        project.getBuildersList().add(environment);
        project.getBuildersList().add(Functions.isWindows() ? new BatchFile("exit 0") : new Shell("true"));

        FreeStyleBuild build = j.buildAndAssertSuccess(project);

        assertEquals(200_000, build.getDescription().length());
        assertFalse(environment.getEnvVars().containsKey(VARIABLE));
    }

    @Issue("JENKINS-32472")
    @Test
    void descriptionIsNotABuildParameter() throws Exception {
        project.getBuildersList().add(new DescriptionSetterBuilder(null, "from a step", false));
        project.getPublishersList().add(new DescriptionSetterPublisher(null, null, "from the end", null, false, true));

        FreeStyleBuild build = j.buildAndAssertSuccess(project);

        assertNull(build.getAction(ParametersAction.class));
        assertFalse(build.getBuildVariables().containsKey(VARIABLE));
    }

    @Issue("JENKINS-75776")
    @Test
    void parameterizedBuildKeepsItsOwnParameters() throws Exception {
        project.addProperty(new ParametersDefinitionProperty(new StringParameterDefinition("BRANCH", "main")));
        project.getBuildersList().add(new DescriptionSetterBuilder(null, "text", false));

        FreeStyleBuild build = j.buildAndAssertSuccess(project);

        List<ParametersAction> actions = build.getActions(ParametersAction.class);
        assertEquals(1, actions.size());
        assertEquals(
                List.of("BRANCH"),
                actions.get(0).getAllParameters().stream().map(p -> p.getName()).toList());
    }
}
