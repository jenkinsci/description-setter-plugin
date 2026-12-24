package hudson.plugins.descriptionsetter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.Result;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class FailedBuildDescriptionTest {

    private static JenkinsRule j;

    @BeforeAll
    static void setUp(JenkinsRule rule) {
        j = rule;
    }

    @Issue("JENKINS-5890")
    @Test
    void settingsLeftBlankOnTheConfigurationPageAreNotUsed() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getPublishersList().add(new DescriptionSetterPublisher("version (.*)", null, null, null, false, false));
        j.configRoundtrip(project);
        DescriptionSetterPublisher saved = project.getPublishersList().get(DescriptionSetterPublisher.class);
        assertEquals("", saved.getRegexpForFailed(), "the page saves a blank field as an empty string");
        project.getBuildersList().add(new TestBuilder("version 1.0", Result.FAILURE));

        FreeStyleBuild build = j.buildAndAssertStatus(Result.FAILURE, project);

        assertEquals("1.0", build.getDescription());
    }

    @Issue("JENKINS-5890")
    @Test
    void blankSettingsDoNotClearAnEarlierDescription() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new DescriptionSetterBuilder("", "set by a build step", false));
        project.getBuildersList().add(new TestBuilder("compilation error", Result.FAILURE));
        project.getPublishersList().add(new DescriptionSetterPublisher("version (.*)", "", null, null, false, false));

        FreeStyleBuild build = j.buildAndAssertStatus(Result.FAILURE, project);

        assertEquals("set by a build step", build.getDescription());
    }

    @Test
    void emptyElementsInConfigXmlAreNotUsed() throws Exception {
        String xml = """
                <project>
                  <builders/>
                  <publishers>
                    <hudson.plugins.descriptionsetter.DescriptionSetterPublisher>
                      <regexp>version (.*)</regexp>
                      <regexpForFailed></regexpForFailed>
                      <descriptionForFailed></descriptionForFailed>
                    </hudson.plugins.descriptionsetter.DescriptionSetterPublisher>
                  </publishers>
                </project>
                """;
        FreeStyleProject project = (FreeStyleProject) j.jenkins.createProjectFromXML(
                "empty-elements", new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        project.getBuildersList().add(new TestBuilder("version 1.0", Result.FAILURE));

        FreeStyleBuild build = j.buildAndAssertStatus(Result.FAILURE, project);

        assertEquals("1.0", build.getDescription());
    }

    @ParameterizedTest
    @CsvSource(
            nullValues = "null",
            value = {
                // a regular expression for failed builds replaces the normal one, even if it does not match
                "ERROR (.*), null,                   broken",
                "ERROR (.*), failed: \\1,            failed: broken",
                "FATAL (.*), null,                   null",
                // a description on its own is a fixed text
                "'',         failed,                 failed",
                "null,       failed,                 failed",
                "'',         failed #${BUILD_NUMBER}, failed #1",
            })
    void settingsForFailedBuilds(String regexpForFailed, String descriptionForFailed, String expected)
            throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new TestBuilder("version 1.0\nERROR broken", Result.FAILURE));
        project.getPublishersList()
                .add(new DescriptionSetterPublisher(
                        "version (.*)", regexpForFailed, "normal \\1", descriptionForFailed, false, false));

        FreeStyleBuild build = j.buildAndAssertStatus(Result.FAILURE, project);

        assertEquals(expected, build.getDescription());
    }
}
