package io.github.chris2011.netbeans.plugins.nbsshfs.project;

import org.netbeans.api.project.ui.OpenProjects;
import org.netbeans.spi.project.ActionProvider;
import org.openide.util.Lookup;

final class RemoteProjectActionProvider implements ActionProvider {

    private final RemoteProject project;

    RemoteProjectActionProvider(RemoteProject project) {
        this.project = project;
    }

    @Override
    public String[] getSupportedActions() {
        return new String[]{ COMMAND_DELETE };
    }

    @Override
    public void invokeAction(String command, Lookup context) throws IllegalArgumentException {
        if (COMMAND_DELETE.equals(command)) {
            OpenProjects.getDefault().close(new org.netbeans.api.project.Project[]{ project });
            RemoteProjectFactory.unregister(project);
        }
    }

    @Override
    public boolean isActionEnabled(String command, Lookup context) throws IllegalArgumentException {
        return COMMAND_DELETE.equals(command);
    }
}
