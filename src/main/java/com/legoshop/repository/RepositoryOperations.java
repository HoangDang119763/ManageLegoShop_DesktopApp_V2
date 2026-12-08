package com.legoshop.repository;

import java.util.ArrayList;

public interface RepositoryOperations <T, K> {
    ArrayList<T> getAll();
    T getById(K id);
    boolean insert(T obj);
    boolean update(T obj);
    boolean delete(K id);
}
