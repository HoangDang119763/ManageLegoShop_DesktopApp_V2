package com.legoshop.ui.navigation;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;

@Component
public class ViewLoader {
    private final ApplicationContext context;

    public ViewLoader(ApplicationContext context) {
        this.context = context;
    }

    public FXMLLoader createLoader(String resourcePath) {
        URL resource = ViewLoader.class.getResource(resourcePath);
        if (resource == null) {
            throw new IllegalArgumentException("FXML resource not found: " + resourcePath);
        }

        FXMLLoader loader = new FXMLLoader(resource, com.legoshop.util.AppMessages.bundle());
        loader.setControllerFactory(this::createController);
        return loader;
    }

    public Parent load(String resourcePath) throws IOException {
        return createLoader(resourcePath).load();
    }

    private Object createController(Class<?> controllerType) {
        if (context.getBeanNamesForType(controllerType).length > 0) {
            return context.getBean(controllerType);
        }
        try {
            var constructor = controllerType.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (NoSuchMethodException | InstantiationException | IllegalAccessException |
                 InvocationTargetException e) {
            throw new IllegalStateException("Legacy controller cannot be created: "
                    + controllerType.getName(), e);
        }
    }
}
