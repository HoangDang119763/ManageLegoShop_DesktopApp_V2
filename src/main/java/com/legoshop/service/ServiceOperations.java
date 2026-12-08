package com.legoshop.service;

import java.util.ArrayList;

public interface ServiceOperations<T, K> {
    ArrayList<T> getAll();

    T getById(K id);

    boolean exists(K id);
}