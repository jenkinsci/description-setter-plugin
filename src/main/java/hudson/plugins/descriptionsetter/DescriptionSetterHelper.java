package hudson.plugins.descriptionsetter;

import hudson.EnvVars;
import hudson.model.AbstractBuild;
import hudson.model.BuildListener;
import java.io.BufferedReader;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import jenkins.model.Jenkins;

/**
 * Helper class that performs common functionality used by both
 * DescriptionSetterBuilder and DescriptionSetterPublisher.
 *
 */
public class DescriptionSetterHelper {

    private static final String LOG_PREFIX = "[description-setter]";

    private static final Pattern ESCAPED_CHARACTER_OR_VARIABLE = Pattern.compile("\\\\.|\\$\\{([A-Za-z0-9_.]+)\\}");

    /**
     * Sets the description on the given build based on the specified regular
     * expression and description.
     *
     * @param build the build whose description to set.
     * @param listener the build listener to report events to.
     * @param regexp the regular expression to apply to the build log.
     * @param description the description to set.
     * @return true, regardless of if the regular expression matched and a
     *         description could be set or not.
     * @throws InterruptedException if the build is interrupted by the user.
     */
    public static boolean setDescription(
            AbstractBuild<?, ?> build, BuildListener listener, String regexp, String description)
            throws InterruptedException {
        return setDescription(build, listener, regexp, description, true);
    }

    /**
     * Sets the description on the given build based on the specified regular
     * expression and description.
     *
     * @param build the build whose description to set.
     * @param listener the build listener to report events to.
     * @param regexp the regular expression to apply to the build log.
     * @param description the description to set.
     * @param appendMode if true, description is added to the current one
     * @return true, regardless of if the regular expression matched and a
     *         description could be set or not.
     * @throws InterruptedException if the build is interrupted by the user.
     */
    public static boolean setDescription(
            AbstractBuild<?, ?> build, BuildListener listener, String regexp, String description, boolean appendMode)
            throws InterruptedException {
        try {
            String result = null;

            Matcher matcher = parseLog(build, expandVariables(regexp, build, listener));
            if (matcher != null) {
                result = getExpandedDescription(matcher, description);
                result = build.getEnvironment(listener).expand(result);
            } else {
                if (regexp == null && description != null) {
                    result = build.getEnvironment(listener).expand(description);
                }
            }

            if (result == null) {
                listener.getLogger().println(LOG_PREFIX + " Could not determine description.");
                return true;
            }

            result = urlify(result);

            build.addAction(new DescriptionSetterAction(result));

            /* Don't want a runtime dependency on OWASP markup formatter plugin */
            String formatter = Jenkins.get().getMarkupFormatter().getClass().getName();
            String htmlBreak = formatter.contains("HtmlMarkup") ? "<br>" : " ";

            if (build.getDescription() == null) build.setDescription(result);
            else build.setDescription((appendMode ? build.getDescription() + htmlBreak : "") + result);

            listener.getLogger().println(LOG_PREFIX + " Description set: " + result);
        } catch (IOException e) {
            e.printStackTrace(listener.error(LOG_PREFIX + " Error while parsing logs for description-setter"));
        }

        return true;
    }

    private static Matcher parseLog(AbstractBuild<?, ?> build, String regexp) throws IOException {

        if (regexp == null) {
            return null;
        }

        // Assume default encoding and text files
        String line;
        Pattern pattern = Pattern.compile(regexp);
        try (BufferedReader reader = new BufferedReader(build.getLogReader())) {
            while ((line = reader.readLine()) != null) {
                Matcher matcher = pattern.matcher(line);
                if (matcher.find()) {
                    return matcher;
                }
            }
        }
        return null;
    }

    private static String getExpandedDescription(Matcher matcher, String description) {
        String result = description;
        if (result == null) {
            if (matcher.groupCount() == 0) {
                result = "\\0";
            } else {
                result = "\\1";
            }
        }

        // Expand all groups: 1..Count, as well as 0 for the entire pattern
        for (int i = matcher.groupCount(); i >= 0; i--) {
            result = result.replace("\\" + i, matcher.group(i) == null ? "" : matcher.group(i));
        }
        return result;
    }

    /**
     * Replaces ${NAME} in a regular expression with the value of that variable, taken literally
     * and as a group, so that a quantifier after it applies to the whole value.
     * On its own, ${NAME} is a syntax error, so an expression that is already valid is never changed.
     */
    private static String expandVariables(String regexp, AbstractBuild<?, ?> build, BuildListener listener)
            throws IOException, InterruptedException {
        if (regexp == null || isValid(regexp)) {
            return regexp;
        }
        EnvVars variables = build.getEnvironment(listener);
        String expanded = ESCAPED_CHARACTER_OR_VARIABLE.matcher(regexp).replaceAll(match -> {
            String name = match.group(1);
            String value = name == null ? null : variables.get(name);
            return Matcher.quoteReplacement(value == null ? match.group() : "(?:" + Pattern.quote(value) + ")");
        });
        // The error message for an invalid expression shows it as it is configured, without any values.
        return isValid(expanded) ? expanded : regexp;
    }

    private static boolean isValid(String regexp) {
        try {
            Pattern.compile(regexp);
            return true;
        } catch (PatternSyntaxException e) {
            return false;
        }
    }

    private static String urlify(String text) {
        try {
            new URL(text);
            return "<a href=\"%s\">%s</a>".formatted(text, text);
        } catch (MalformedURLException e) {
            return text;
        }
    }
}
