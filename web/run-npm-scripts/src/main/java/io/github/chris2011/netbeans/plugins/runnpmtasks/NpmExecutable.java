package io.github.chris2011.netbeans.plugins.runnpmtasks;

import io.github.chris2011.netbeans.common.utils.ExternalExecutable;
import java.awt.EventQueue;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Future;
import org.apache.commons.lang3.StringUtils;
import org.netbeans.api.annotations.common.CheckForNull;
import org.netbeans.api.annotations.common.NullAllowed;
import org.netbeans.api.extexecution.ExecutionDescriptor;
import org.netbeans.api.project.Project;
import org.openide.filesystems.FileUtil;
import org.openide.util.NbBundle;
import org.openide.util.Utilities;

public class NpmExecutable {

    public static final String NPM_NAME = NodePathFetcher.getNpmPath(); // NOI18N
    public static final String NODE_NAME = NodePathFetcher.getNodePath(); // NOI18N;

    protected final Project project;
    protected final String postCssPath;

    private static final String OPTIONS_PATH = "Html5/NodeJs";

    NpmExecutable(String postCssCliPath, @NullAllowed Project project) {
        assert postCssCliPath != null;

        this.postCssPath = postCssCliPath;
        this.project = project;
    }

    @CheckForNull
    public static NpmExecutable getDefaultNpm(@NullAllowed Project project) {
        return createExecutable(NPM_NAME, project);
    }

    @CheckForNull
    public static NpmExecutable getDefaultNode(@NullAllowed Project project) {
        return createExecutable(NODE_NAME, project);
    }

    private static NpmExecutable createExecutable(String cssNanoCli, Project project) {
        if (Utilities.isMac()) {
            return new NpmExecutable.MacExecutable(cssNanoCli, project);
        }

        return new NpmExecutable(cssNanoCli, project);
    }

    String getCommand() {
        return postCssPath;
    }

    @NbBundle.Messages({
        "# {0} - project name",
        "NpmExecutable.generate=Some CLI ({0})",})
    public Future<Integer> generate(ArrayList params) {
        assert !EventQueue.isDispatchThread();
        assert project != null;

        Future<Integer> task = getExecutable("Execution in progress")
            .additionalParameters(getGenerateParams(params))
            .run(getDescriptor());

        try {
            assert task != null : postCssPath;
        } catch (AssertionError e) {
            e.printStackTrace();
        }

        return task;
    }

    private ExternalExecutable getExecutable(String title) {
        assert title != null;

        return new ExternalExecutable(getCommand())
            .workDir(getWorkDir())
            .displayName(title)
            .optionsPath(OPTIONS_PATH)
            .noOutput(false);
    }

    private ExecutionDescriptor getDescriptor() {
        assert project != null;

        return ExternalExecutable.DEFAULT_EXECUTION_DESCRIPTOR
            .showSuspended(true)
            .optionsPath(OPTIONS_PATH)
            .outLineBased(true)
            .errLineBased(true)
            .postExecution(() -> {
                project.getProjectDirectory().refresh();
            });
    }

    private File getWorkDir() {
        if (project == null) {
            return new File(System.getProperty("java.io.tmpdir"));
        }

        File workDir = FileUtil.toFile(project.getProjectDirectory());

        assert workDir != null : project.getProjectDirectory();

        return workDir;
    }

    private List<String> getGenerateParams(ArrayList paramList) {
        List<String> params = new ArrayList<>(3);

        params.addAll(paramList);
//        params.add(inputFile.getAbsolutePath().replace("\\", "/"));
        return getParams(params);
    }

    List<String> getParams(List<String> params) {
        assert params != null;

        return params;
    }

    //~ Inner classes
    private static final class MacExecutable extends NpmExecutable {

        private static final String BASH_COMMAND = "/bin/bash -lc"; // NOI18N

        MacExecutable(String cssNanoCliPath, Project project) {
            super(cssNanoCliPath, project);
        }

        @Override
        String getCommand() {
            return BASH_COMMAND;
        }

        @Override
        List<String> getParams(List<String> params) {
            StringBuilder sb = new StringBuilder(200);
            sb.append("\""); // NOI18N
            sb.append(postCssPath);
            sb.append("\" \""); // NOI18N
            sb.append(StringUtils.join(super.getParams(params), "\" \"")); // NOI18N
            sb.append("\""); // NOI18N
            return Collections.singletonList(sb.toString());
        }

    }

}
