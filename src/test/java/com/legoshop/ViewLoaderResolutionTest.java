package com.legoshop;

import com.legoshop.ui.navigation.ViewLoader;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ViewLoaderResolutionTest {
    static class LegacyController {
        LegacyController() {}
    }

    static class ManagedController {
        ManagedController() {}
    }

    static class BrokenController {
        BrokenController() { throw new IllegalStateException("bean failed"); }
    }

    @Test
    void resolvesSpringAndLegacyControllersAndKeepsPrototypeIndependent() {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean(ManagedController.class, ManagedController::new,
                    definition -> definition.setScope(BeanDefinition.SCOPE_PROTOTYPE));
            context.refresh();

            var factory = new ViewLoader(context).createLoader("/GUI/LoginUI.fxml").getControllerFactory();
            assertNotSame(factory.call(ManagedController.class), factory.call(ManagedController.class));
            assertNotSame(factory.call(LegacyController.class), factory.call(LegacyController.class));
            assertSame(ManagedController.class, factory.call(ManagedController.class).getClass());
        }
    }

    @Test
    void doesNotFallBackWhenRegisteredBeanFails() {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean(BrokenController.class, BrokenController::new,
                    definition -> definition.setScope(BeanDefinition.SCOPE_PROTOTYPE));
            context.refresh();

            var factory = new ViewLoader(context).createLoader("/GUI/LoginUI.fxml").getControllerFactory();
            assertThrows(BeanCreationException.class, () -> factory.call(BrokenController.class));
        }
    }
}
