package org.codinjutsu.tools.jenkins.view.vcs.action;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 测试兼容各版本的 isInUpdate 反射调用
 *
 * @author whj
 * @date 2026/12/10
 */
class CreatePatchAndBuildActionTest {

    public interface ManagerWithUpdate {
        boolean isInUpdate();
    }

    public interface ManagerWithoutUpdate {
    }

    private static final ClassLoader LOADER = CreatePatchAndBuildActionTest.class.getClassLoader();

    @Test
    void findIsInUpdateOnFirstOwnerDeclaringIt() {
        final Method method = CreatePatchAndBuildAction.findIsInUpdate(LOADER,
                ManagerWithoutUpdate.class.getName(), "does.not.Exist", ManagerWithUpdate.class.getName());
        assertThat(method).isNotNull();
        assertThat(method.getDeclaringClass()).isEqualTo(ManagerWithUpdate.class);
    }

    @Test
    void findIsInUpdateNotAvailable() {
        assertThat(CreatePatchAndBuildAction.findIsInUpdate(LOADER, ManagerWithoutUpdate.class.getName())).isNull();
    }

    @Test
    void invokeIsInUpdate() {
        final Method method = CreatePatchAndBuildAction.findIsInUpdate(LOADER, ManagerWithUpdate.class.getName());
        assertThat(CreatePatchAndBuildAction.isInUpdate((ManagerWithUpdate) () -> true, method)).isTrue();
        assertThat(CreatePatchAndBuildAction.isInUpdate((ManagerWithUpdate) () -> false, method)).isFalse();
    }

    @Test
    void notInUpdateIfMethodMissingOrNotApplicable() {
        final Method method = CreatePatchAndBuildAction.findIsInUpdate(LOADER, ManagerWithUpdate.class.getName());
        assertThat(CreatePatchAndBuildAction.isInUpdate(new Object(), method)).isFalse();
        assertThat(CreatePatchAndBuildAction.isInUpdate((ManagerWithUpdate) () -> true, null)).isFalse();
    }
}
