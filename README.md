# Categorized View

[![Jenkins Plugin](https://img.shields.io/jenkins/plugin/v/categorized-view.svg)](https://plugins.jenkins.io/categorized-view)
[![Jenkins Plugin Installs](https://img.shields.io/jenkins/plugin/i/categorized-view.svg?color=blue)](https://plugins.jenkins.io/categorized-view)
[![Build Status](https://ci.jenkins.io/buildStatus/icon?job=Plugins%2Fcategorized-view-plugin%2Fmaster)](https://ci.jenkins.io/job/Plugins/job/categorized-view-plugin/job/master/)
[![GitHub license](https://img.shields.io/github/license/jenkinsci/categorized-view-plugin.svg)](https://github.com/jenkinsci/categorized-view-plugin/blob/master/LICENSE.txt)
[![Maintenance](https://img.shields.io/maintenance/yes/2025.svg)](https://github.com/jenkinsci/categorized-view-plugin)

Introduce a new kind of view where you can categorize groups of jobs under a single label
created by regular expressions or other criterias that can be implemented as extension points.

## Description

This plugin allows you to create a new view that is very similar to the standard Jenkins List Views,
but where you can group jobs and categorize them according to regular expressions.
The functionality is better explained with images.

Let's suppose you have several jobs with a common prefix,
such as the software version of a specific branch.
The versions follow a pattern.
For example, this is the usual "All" view for the jobs:

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/cat-all-view-sample-dark.webp">
  <img alt="All view listing the version jobs" src="docs/images/cat-all-view-sample.webp">
</picture>

You start by creating a "Categorized Jobs View" from the view creation button,
and you will find the following new section (Job group categorization):

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/catview-config-sample-dark.webp">
  <img alt="Job group categorization section of the view configuration" src="docs/images/catview-config-sample.webp">
</picture>

Besides the categorization configuration, all the other options apply without any changes.
After you create the view, the result will be the following:

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/catview-sample-dark.webp">
  <img alt="Categorized view with expanded branch categories" src="docs/images/catview-sample.webp">
</picture>

That is, the jobs are now categorized under the labels derived from the regular expression.

## Usage

To create the view, just follow the usual procedure to add new views
and you will find a new type of view named "Categorized Jobs View".

The configuration page has a new section, "Job group categorization".
You can add as many expressions as you want.
For each expression, there are two fields:

- Regex for categorization: regular expression to match job names that will be part of this category
- Naming Rule: The name of the category. You can use $1 to use the match to create the category name.

You are not forced to use complex regular expressions.
Let's suppose you just want to add some specific jobs to a given category.
You can use the following:

- Regex for categorization: `^Name of Job 1\|Name of Job 2\|...$`
- Naming Rule: My Jobs

Just notice that I put ^ and $,
which are regular expressions meta symbols to match start and end of string.
You have to put it to make sure you won't get other jobs
whose name contains the jobs listed above (such as "foo Name of Job 1").

A few things to keep in mind:

- The groups are not mutually exclusive. It is possible for two distinct groups to have a non empty intersection of jobs.
- If you create multiple rules that map to the same group, it will be a single group. It won't create multiple groups with the same name (as expected)

### Nested groups

Enable **Create nested groups from slash-separated category names** in the view configuration.
Naming rules such as `FootLocker/FLX User` and `FootLocker/Non-FLX User` create two
subgroups beneath FootLocker. Capture substitutions such as `$1/$2` can generate
the hierarchy from job names, and more slashes add further levels.

Groups can be expanded and collapsed independently. Parent status, health, and build
summaries include descendant jobs. Jobs can still appear in multiple groups, and
rules targeting the same path share a group. Empty path segments are treated as a
literal category name. Nesting is disabled by default, preserving existing names containing `/`.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/nested-groups-dark.webp">
  <img alt="Nested categories with three grouping levels" src="docs/images/nested-groups.webp">
</picture>

### Category header columns

Category headers support the Job and Indented Job labels, Status, Weather, Last Success,
Last Failure, and Last Duration columns. Summaries include descendant jobs; the status-ignore
expression affects only status color. Build columns use the most recent matching descendant
build, and Weather uses the lowest descendant health score. The optional Ownership plugin's
Primary Owner column shows a shared primary owner, ignoring unowned jobs.

Other columns, including build actions and subclasses of the supported columns, render an
empty cell on category headers and continue rendering normally on job rows. Hiding aggregated
information leaves only the label columns.
`GroupTopLevelItem` remains a compatibility adapter for these supported columns; categories
are transient display rows with no item page, persisted configuration, or build actions.
Group membership and aggregate calculations reside in `CategoryGroup`.
