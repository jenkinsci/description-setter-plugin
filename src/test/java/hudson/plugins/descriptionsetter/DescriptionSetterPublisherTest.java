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
class DescriptionSetterPublisherTest {

    private JenkinsRule j;

    @BeforeEach
    void setUp(JenkinsRule rule) {
        j = rule;
    }

    @Test
    void successDefaultDescription() throws Exception {
        assertEquals("one", getDescription("text one", Result.SUCCESS, "text (.*)", null, null, null));
    }

    @Test
    void successConfiguredDescription() throws Exception {
        assertEquals(
                "description one",
                getDescription("text one", Result.SUCCESS, "text (.*)", null, "description \\1", null));
    }

    @Test
    void successConfiguredDescription2() throws Exception {
        assertEquals(
                "description one two",
                getDescription(
                        "text one two", Result.SUCCESS, "text (\\w+) (\\w+)", null, "description \\1 \\2", null));
    }

    @Test
    void failureWithNoFailureRegex() throws Exception {
        assertEquals("one", getDescription("text one", Result.FAILURE, "text (.*)", null, null, null));
    }

    @Test
    void failureWithFailureRegexAndDefaultDescription() throws Exception {
        assertEquals("text", getDescription("text one", Result.FAILURE, "text (.*)", "(.*) one", null, null));
    }

    @Test
    void failureWithFailureRegexAndConfiguredDescription() throws Exception {
        assertEquals(
                "description text",
                getDescription("text one", Result.FAILURE, "text (.*)", "(.*) one", null, "description \\1"));
    }

    @Test
    void successWithFixedDescription() throws Exception {
        assertEquals(
                "description success",
                getDescription("xxx", Result.SUCCESS, null, null, "description success", "description failure"));
    }

    @Test
    void failureWithFixedDescription() throws Exception {
        assertEquals(
                "description failure",
                getDescription("xxx", Result.FAILURE, null, null, "description success", "description failure"));
    }

    @Test
    void successNoMatch() throws Exception {
        assertNull(getDescription("xxx", Result.SUCCESS, "regex", null, "description success", null));
    }

    @Test
    void url() throws Exception {
        assertEquals(
                "<a href=\"http://foo/bar\">http://foo/bar</a>",
                getDescription("url:http://foo/bar", Result.SUCCESS, "url:(.*)", null, null, null));
    }

    @Test
    void nullMatch1() throws Exception {
        assertEquals(
                "Match=(MatchOne) MatchTwo",
                getDescription(
                        "Prefix: MatchOne MatchTwo",
                        Result.SUCCESS,
                        "^Prefix: (\\S+)( .*)?$",
                        null,
                        "Match=(\\1)\\2",
                        null));
    }

    @Test
    void nullMatch2() throws Exception {
        assertEquals(
                "Match=(MatchOne)",
                getDescription(
                        "Prefix: MatchOne", Result.SUCCESS, "^Prefix: (\\S+)( .*)?$", null, "Match=(\\1)\\2", null));
    }

    @Test
    void appendDescriptionInPublisher() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new DescriptionSetterBuilder("", "test1", false));
        project.getPublishersList().add(new DescriptionSetterPublisher("", "", "test2", "", false, true));
        FreeStyleBuild build = project.scheduleBuild2(0).get();
        assertEquals("test1 test2", build.getDescription());

        /* Use the safe HTML markup formatter */
        j.jenkins.setMarkupFormatter(new RawHtmlMarkupFormatter(false));
        FreeStyleBuild buildWithFormatter = project.scheduleBuild2(0).get();
        assertEquals("test1<br>test2", buildWithFormatter.getDescription());
    }

    @Test
    void rewriteDescriptionInPublisher() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new DescriptionSetterBuilder("", "test1", false));
        project.getPublishersList().add(new DescriptionSetterPublisher("", "", "test2", "", false, false));
        FreeStyleBuild build = project.scheduleBuild2(0).get();
        assertEquals("test2", build.getDescription());
    }

    private String getDescription(
            String text,
            Result result,
            String regexp,
            String regexpForFailed,
            String description,
            String descriptionForFailed,
            boolean appendMode)
            throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new TestBuilder(text, result));
        project.getPublishersList()
                .add(new DescriptionSetterPublisher(
                        regexp, regexpForFailed, description, descriptionForFailed, false, appendMode));
        FreeStyleBuild build = project.scheduleBuild2(0).get();
        return build.getDescription();
    }

    private String getDescription(
            String text,
            Result result,
            String regexp,
            String regexpForFailed,
            String description,
            String descriptionForFailed)
            throws Exception {
        return getDescription(text, result, regexp, regexpForFailed, description, descriptionForFailed, true);
    }
}
