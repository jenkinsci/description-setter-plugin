package hudson.plugins.descriptionsetter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import hudson.markup.RawHtmlMarkupFormatter;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class DescriptionSetterBuilderTest {

    private JenkinsRule j;

    @BeforeEach
    void setUp(JenkinsRule rule) {
        j = rule;
    }

    @Test
    void successDefaultDescription() throws Exception {
        assertEquals("one", getDescription("text one", Result.SUCCESS, "text (.*)", null));
    }

    @Test
    void successConfiguredDescription() throws Exception {
        assertEquals("description one", getDescription("text one", Result.SUCCESS, "text (.*)", "description \\1"));
    }

    @Test
    void successConfiguredDescription2() throws Exception {
        assertEquals(
                "description one two",
                getDescription("text one two", Result.SUCCESS, "text (\\w+) (\\w+)", "description \\1 \\2"));
    }

    @Test
    void failureWithNoFailureRegex() throws Exception {
        assertEquals("one", getDescription("text one", Result.FAILURE, "text (.*)", null));
    }

    @Test
    void successWithFixedDescription() throws Exception {
        assertEquals("description success", getDescription("xxx", Result.SUCCESS, null, "description success"));
    }

    @Test
    void successNoMatch() throws Exception {
        assertNull(getDescription("xxx", Result.SUCCESS, "regex", "description success"));
    }

    @Test
    void url() throws Exception {
        assertEquals(
                "<a href=\"http://foo/bar\">http://foo/bar</a>",
                getDescription("url:http://foo/bar", Result.SUCCESS, "url:(.*)", null));
    }

    @Test
    void nullMatch1() throws Exception {
        assertEquals(
                "Match=(MatchOne) MatchTwo",
                getDescription(
                        "Prefix: MatchOne MatchTwo", Result.SUCCESS, "^Prefix: (\\S+)( .*)?$", "Match=(\\1)\\2"));
    }

    @Test
    void nullMatch2() throws Exception {
        assertEquals(
                "Match=(MatchOne)",
                getDescription("Prefix: MatchOne", Result.SUCCESS, "^Prefix: (\\S+)( .*)?$", "Match=(\\1)\\2"));
    }

    @Test
    void appendDescriptionInBuilder() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new DescriptionSetterBuilder("", "test1", false));
        project.getBuildersList().add(new DescriptionSetterBuilder("", "test2", true));
        FreeStyleBuild build = project.scheduleBuild2(0).get();
        assertEquals("test1 test2", build.getDescription());

        /* Use the safe HTML markup formatter */
        j.jenkins.setMarkupFormatter(new RawHtmlMarkupFormatter(false));
        FreeStyleBuild buildWithFormatter = project.scheduleBuild2(0).get();
        assertEquals("test1<br>test2", buildWithFormatter.getDescription());
    }

    @Test
    void rewriteDescriptionInBuilder() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new DescriptionSetterBuilder("", "test1", false));
        project.getBuildersList().add(new DescriptionSetterBuilder("", "test2", false));
        FreeStyleBuild build = project.scheduleBuild2(0).get();
        assertEquals("test2", build.getDescription());
    }

    private String getDescription(String text, Result result, String regexp, String description, boolean appendMode)
            throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new TestBuilder(text, result));
        project.getBuildersList().add(new DescriptionSetterBuilder(regexp, description, appendMode));
        FreeStyleBuild build = project.scheduleBuild2(0).get();
        return build.getDescription();
    }

    private String getDescription(String text, Result result, String regexp, String description) throws Exception {
        return getDescription(text, result, regexp, description, true);
    }
}
