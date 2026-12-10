package org.jenkinsci.plugins.categorizedview;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import hudson.Extension;
import hudson.Util;
import hudson.model.Descriptor;
import hudson.model.Descriptor.FormException;
import hudson.model.ListView;
import hudson.model.TopLevelItem;
import hudson.model.ViewDescriptor;
import hudson.model.ViewGroup;
import hudson.util.DescribableList;
import hudson.util.FormValidation;
import hudson.views.JobColumn;
import hudson.views.LastDurationColumn;
import hudson.views.LastFailureColumn;
import hudson.views.LastSuccessColumn;
import hudson.views.ListViewColumn;
import hudson.views.StatusColumn;
import hudson.views.WeatherColumn;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.kohsuke.stapler.DataBoundConstructor;
import org.kohsuke.stapler.QueryParameter;
import org.kohsuke.stapler.StaplerRequest2;

public class CategorizedJobsView extends ListView {
    private static final Logger LOGGER = Logger.getLogger(CategorizedJobsView.class.getName());
    private List<GroupingRule> groupingRules = new ArrayList<>();
    private String regexToIgnoreOnColorComputing = "";
    private transient String compiledIgnoreRegex;
    private transient Pattern ignorePattern;
    private boolean hideAggregatedInfoOnCategories;
    private boolean nestedGroups;
    private boolean sortAlphabetically;

    private DescribableList<CategorizationCriteria, Descriptor<CategorizationCriteria>> categorizationCriteria;

    @DataBoundConstructor
    @SuppressFBWarnings(
            value = "MC_OVERRIDABLE_METHOD_CALL_IN_CONSTRUCTOR",
            justification = "migrateOldFormat only uses fields initialized before the call")
    public CategorizedJobsView(final String name) {
        super(name);
        migrateOldFormat();
    }

    public CategorizedJobsView(final String name, final ViewGroup owner) {
        super(name, owner);
    }

    public List<TopLevelItem> getGroupedItems() {
        CategorizedItemsBuilder categorizedItemsBuilder;
        if (categorizationCriteria == null) {
            categorizedItemsBuilder = new CategorizedItemsBuilder(
                    super.getItems(),
                    groupingRules,
                    getIgnorePattern(),
                    nestedGroups,
                    sortAlphabetically,
                    getOwner().getItemGroup());
        } else {
            categorizedItemsBuilder = new CategorizedItemsBuilder(
                    super.getItems(),
                    categorizationCriteria.toList(),
                    getIgnorePattern(),
                    nestedGroups,
                    sortAlphabetically,
                    getOwner().getItemGroup());
        }

        return categorizedItemsBuilder.getRegroupedItems();
    }

    private synchronized Pattern getIgnorePattern() {
        String regex = getRegexToIgnoreOnColorComputing();
        if (!regex.equals(compiledIgnoreRegex)) {
            ignorePattern = CategoryGroup.compileIgnorePattern(regex);
            // Remember invalid expressions too, so rebuilding groups does not repeat the warning.
            compiledIgnoreRegex = regex;
        }
        return ignorePattern;
    }

    public String getRegexToIgnoreOnColorComputing() {
        if (regexToIgnoreOnColorComputing == null) {
            return "";
        }
        return regexToIgnoreOnColorComputing;
    }

    public void migrateOldFormat() {
        if (categorizationCriteria != null) {
            return;
        }

        if (groupingRules == null || groupingRules.size() == 0) {
            categorizationCriteria = new DescribableList<>(this);
        } else {
            categorizationCriteria = new DescribableList<>(this, groupingRules);
            groupingRules.clear();
        }
    }

    @Override
    protected void submit(final StaplerRequest2 req) throws ServletException, FormException, IOException {
        String ignoreRegex = req.getParameter("regexToIgnoreOnColorComputing");
        try {
            if (ignoreRegex != null && !ignoreRegex.isEmpty()) {
                Pattern.compile(ignoreRegex);
            }
        } catch (PatternSyntaxException e) {
            throw new FormException(
                    "Invalid regular expression for aggregate status.", e, "regexToIgnoreOnColorComputing");
        }
        List<CategorizationCriteria> criteria = Descriptor.newInstancesFromHeteroList(
                req, req.getSubmittedForm(), "categorizationCriteria", CategorizationCriteria.all());
        super.submit(req);
        categorizationCriteria.replaceBy(criteria);
        regexToIgnoreOnColorComputing = ignoreRegex;
        hideAggregatedInfoOnCategories = req.getSubmittedForm().optBoolean("hideAggregatedInfoOnCategories");
        nestedGroups = req.getSubmittedForm().optBoolean("nestedGroups");
        sortAlphabetically = req.getSubmittedForm().optBoolean("sortAlphabetically");
    }

    public DescribableList<CategorizationCriteria, Descriptor<CategorizationCriteria>> getCategorizationCriteria() {
        migrateOldFormat();
        return categorizationCriteria;
    }

    public String getGroupClassFor(final TopLevelItem item) {
        return item instanceof GroupTopLevelItem group ? group.getGroupClass() : "";
    }

    public boolean hasLink(final TopLevelItem item) {
        return item.getUrl() != null;
    }

    public boolean isGroupTopLevelItem(final TopLevelItem item) {
        return item instanceof GroupTopLevelItem;
    }

    public boolean isHideAggregatedInfoOnCategories() {
        return hideAggregatedInfoOnCategories;
    }

    public boolean isNestedGroups() {
        return nestedGroups;
    }

    public boolean isSortAlphabetically() {
        return sortAlphabetically;
    }

    public boolean isNameOnlyColumnOnCategoryHeader(final ListViewColumn column) {
        return column.getClass() == JobColumn.class;
    }

    public boolean isWeatherColumnOnCategoryHeader(final ListViewColumn column) {
        return column.getClass() == WeatherColumn.class && isColumnVisibleOnCategoryHeader(column);
    }

    public boolean isLastSuccessColumnOnCategoryHeader(final ListViewColumn column) {
        return column.getClass() == LastSuccessColumn.class && isColumnVisibleOnCategoryHeader(column);
    }

    public boolean isLastFailureColumnOnCategoryHeader(final ListViewColumn column) {
        return column.getClass() == LastFailureColumn.class && isColumnVisibleOnCategoryHeader(column);
    }

    // Name columns always stay visible so a category remains identifiable. Other columns are
    // shown only if they have a meaningful category aggregate; the rest render as empty cells.
    public boolean isColumnVisibleOnCategoryHeader(final ListViewColumn column) {
        Class<?> type = column.getClass();
        if (type == JobColumn.class || type == IndentedJobColumn.class) {
            return true;
        }
        if (hideAggregatedInfoOnCategories) {
            return false;
        }
        return type == StatusColumn.class
                || type == WeatherColumn.class
                || type == LastSuccessColumn.class
                || type == LastFailureColumn.class
                || type == LastDurationColumn.class
                // Name-based check avoids linking the optional ownership plugin when it is absent.
                || type.getName().equals("com.synopsys.arc.jenkins.plugins.ownership.jobs.JobOwnerColumn");
    }

    @Extension
    public static final class DescriptorImpl extends ViewDescriptor {
        @Override
        public String getDisplayName() {
            return "Categorized Jobs View";
        }

        public FormValidation doCheckRegexToIgnoreOnColorComputing(@QueryParameter final String value) {
            return doCheckIncludeRegex(value);
        }

        public FormValidation doCheckIncludeRegex(@QueryParameter final String value) {
            String v = Util.fixEmpty(value);
            if (v != null) {
                try {
                    Pattern.compile(v);
                } catch (PatternSyntaxException pse) {
                    return FormValidation.error(pse.getMessage());
                }
            }
            return FormValidation.ok();
        }
    }

    @Override
    protected void initColumns() {
        try {
            Field field = ListView.class.getDeclaredField("columns");
            field.setAccessible(true);
            Object columns = field.get(this);
            if (columns == null) {
                field.set(
                        this,
                        new DescribableList<>(
                                this, CategorizedJobsListViewColumn.createDefaultCategorizedInitialColumnList()));
            }
        } catch (NoSuchFieldException | IllegalAccessException e) {
            LOGGER.log(Level.WARNING, "Could not install the default categorized columns", e);
        }
    }
}
