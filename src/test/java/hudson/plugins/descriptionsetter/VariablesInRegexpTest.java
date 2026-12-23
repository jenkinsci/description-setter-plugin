package hudson.plugins.descriptionsetter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.Result;
import hudson.slaves.EnvironmentVariablesNodeProperty;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class VariablesInRegexpTest {

    private static JenkinsRule j;

    @BeforeAll
    static void setUp(JenkinsRule rule) {
        j = rule;
        j.jenkins
                .getGlobalNodeProperties()
                .add(new EnvironmentVariablesNodeProperty(
                        new EnvironmentVariablesNodeProperty.Entry("PRODUCT", "shop"),
                        new EnvironmentVariablesNodeProperty.Entry("BRANCH", "fix/a+b")));
    }

    @Issue("JENKINS-10597")
    @ParameterizedTest
    @CsvSource({
        "'cart 1.0\nshop 2.0', ${PRODUCT} (.*),            2.0",
        "'cart 1.0\nshop 2.0', ^(?:${PRODUCT}|x) (.*)$,    2.0",
        // the value is text, not a regular expression
        "'fix/aab 1\nfix/a+b 2', ${BRANCH} (.*),           2",
        "'shop fix/a+b 3', ${PRODUCT} ${BRANCH} (.*),      3",
        // a quantifier applies to the whole value
        "'cart 1.0', ^cart${PRODUCT}? (.*),                1.0",
        "'my-shopshop 2.0', ^my-${PRODUCT}+ (.*),          2.0",
    })
    void variable(String log, String regexp, String expected) throws Exception {
        FreeStyleBuild build = j.buildAndAssertSuccess(project(log, Result.SUCCESS, regexp));

        assertEquals(expected, build.getDescription());
    }

    @Issue("JENKINS-10597")
    @Test
    void variableForFailedBuilds() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new TestBuilder("shop 1.0\nshop ERROR 42", Result.FAILURE));
        project.getPublishersList()
                .add(new DescriptionSetterPublisher(
                        "${PRODUCT} (.*)", "${PRODUCT} ERROR (.*)", null, "error \\1", false, false));

        FreeStyleBuild build = j.buildAndAssertStatus(Result.FAILURE, project);

        assertEquals("error 42", build.getDescription());
    }

    /** Whatever is valid without variables keeps its meaning. */
    @ParameterizedTest
    @CsvSource(
            nullValues = "null",
            value = {
                "shop 1.0,          shop (.*)$,           1.0",
                "a$b,               a\\$(.*),             b",
                "price $PRODUCT 5,  \\$PRODUCT (.*),      5",
                "$PRODUCT 5,        $PRODUCT (.*),        null",
                "a ${PRODUCT} 6,    \\$\\{PRODUCT\\} (.*), 6",
                "a ${PRODUCT} 7,    \\Q${PRODUCT}\\E (.*), 7",
                "a} 8,              [${PRODUCT}] (.*),    8",
            })
    void validExpressionIsNotChanged(String log, String regexp, String expected) throws Exception {
        FreeStyleBuild build = j.buildAndAssertSuccess(project(log, Result.SUCCESS, regexp));

        assertEquals(expected, build.getDescription());
    }

    @ParameterizedTest
    @ValueSource(strings = {"${NOT_SET} (.*)", "${PRODUCT} ${NOT_SET} (.*)", "\\${PRODUCT} (.*)", "${PRODUCT} (.*"})
    void invalidExpressionStillFailsTheBuild(String regexp) throws Exception {
        FreeStyleBuild build = j.buildAndAssertStatus(Result.FAILURE, project("shop 1.0", Result.SUCCESS, regexp));

        assertNull(build.getDescription());
        j.assertLogContains("java.util.regex.PatternSyntaxException", build);
        // the message shows the expression as it is configured
        j.assertLogContains(regexp, build);
    }

    @Issue("JENKINS-19130")
    @Test
    void variableInDescriptionWithoutRegexp() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new DescriptionSetterBuilder(null, "${PRODUCT} #$BUILD_NUMBER", false));

        assertEquals("shop #1", j.buildAndAssertSuccess(project).getDescription());
    }

    private static FreeStyleProject project(String log, Result result, String regexp) throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new TestBuilder(log, result));
        project.getBuildersList().add(new DescriptionSetterBuilder(regexp, null, false));
        return project;
    }
}
