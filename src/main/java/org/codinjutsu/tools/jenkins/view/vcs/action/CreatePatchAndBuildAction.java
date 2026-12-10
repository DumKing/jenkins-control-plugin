/*
 * Copyright (c) 2013 David Boissier
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.codinjutsu.tools.jenkins.view.vcs.action;

import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.VcsDataKeys;
import com.intellij.openapi.vcs.changes.ChangeList;
import com.intellij.openapi.vcs.changes.ChangeListManager;
import lombok.Value;
import org.codinjutsu.tools.jenkins.view.BrowserPanel;
import org.codinjutsu.tools.jenkins.view.action.ActionUtil;
import org.codinjutsu.tools.jenkins.view.vcs.SelectJobDialog;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;

import javax.swing.*;
import java.awt.*;
import java.lang.reflect.Method;
import java.util.*;

/**
 * CreatePatchAndBuildAction class
 *
 * @author Yuri Novitsky
 */
public class CreatePatchAndBuildAction extends AnAction {

    public void actionPerformed(AnActionEvent event) {
        getProjectChangeList(event).ifPresent(this::actionPerformed);
    }

    private void actionPerformed(ProjectChangeList projectChangeList) {
        if (!projectChangeList.getChangeLists().isEmpty()) {
            showDialog(projectChangeList);
        }
    }

    private void showDialog(ProjectChangeList projectChangeList) {
        SwingUtilities.invokeLater(() -> {
            final BrowserPanel browserPanel = BrowserPanel.getInstance(projectChangeList.getProject());

            SelectJobDialog dialog = new SelectJobDialog(projectChangeList.getChangeLists(),
                    browserPanel.getAllJobs(), projectChangeList.getProject());
            dialog.setLocationRelativeTo(null);
            dialog.setMaximumSize(new Dimension(300, 200));
            dialog.pack();
            dialog.setVisible(true);
        });
    }

    @Override
    public void update(AnActionEvent event) {
        boolean enabled = getProjectChangeList(event).map(this::isEnabled).orElse(Boolean.FALSE);
        event.getPresentation().setEnabled(enabled);
    }

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    private boolean isEnabled(ProjectChangeList projectChangeList) {
        boolean enabled = false;

        final Collection<ChangeList> selectedChangeLists = projectChangeList.getChangeLists();
        if (!selectedChangeLists.isEmpty()) {
            final ChangeListManager changeListManager = ChangeListManager.getInstance(projectChangeList.getProject());
            if (!isInUpdate(changeListManager)) {
                for (ChangeList list : selectedChangeLists) {
                    if (!list.getChanges().isEmpty()) {
                        enabled = true;
                        break;
                    }
                }
            }
        }
        return enabled;
    }

    /**
     * {@code isInUpdate()} is declared on the experimental {@code ChangeListManagerEx} up to 2025.x and on
     * {@link ChangeListManager} in newer versions. It is looked up reflectively to support both without
     * using experimental API.
     */
    @VisibleForTesting
    static boolean isInUpdate(@NotNull Object changeListManager) {
        return isInUpdate(changeListManager, IS_IN_UPDATE);
    }

    @VisibleForTesting
    static boolean isInUpdate(@NotNull Object changeListManager, @Nullable Method isInUpdate) {
        if (isInUpdate == null || !isInUpdate.getDeclaringClass().isInstance(changeListManager)) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isInUpdate.invoke(changeListManager));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    @VisibleForTesting
    static @Nullable Method findIsInUpdate(@NotNull ClassLoader classLoader, @NotNull String... owners) {
        for (String owner : owners) {
            try {
                return Class.forName(owner, false, classLoader).getMethod("isInUpdate");
            } catch (ReflectiveOperationException | LinkageError e) {
                // try next owner
            }
        }
        return null;
    }

    private static final String CHANGE_LIST_MANAGER_EX = "com.intellij.openapi.vcs.changes.ChangeListManagerEx";
    private static final Method IS_IN_UPDATE = findIsInUpdate(ChangeListManager.class.getClassLoader(),
            ChangeListManager.class.getName(), CHANGE_LIST_MANAGER_EX);

    @NotNull
    private Collection<ChangeList> getSelectedChangeLists(DataContext dataContext) {
        final ChangeList[] changeLists = VcsDataKeys.CHANGE_LISTS.getData(dataContext);
        return changeLists == null ? Collections.emptySet() : new ArrayList<>(Arrays.asList(changeLists));
    }

    @NotNull
    private Optional<ProjectChangeList> getProjectChangeList(AnActionEvent event) {
        return ActionUtil.getProject(event)
                .map(project -> new ProjectChangeList(project, getSelectedChangeLists(event.getDataContext())));
    }

    @Value
    private static class ProjectChangeList {
        @NotNull
        private final Project project;
        @NotNull
        private Collection<ChangeList> changeLists;
    }
}
