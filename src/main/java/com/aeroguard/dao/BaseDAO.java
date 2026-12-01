package com.aeroguard.dao;

import com.aeroguard.exceptions.DatabaseOperationException;

import java.util.List;
import java.util.Optional;

/**
 * Generic DAO contract enforcing consistent CRUD operations across all JDBC repositories.
 */
public interface BaseDAO<T, ID> {

    T save(T entity) throws DatabaseOperationException;

    Optional<T> findById(ID id) throws DatabaseOperationException;

    List<T> findAll() throws DatabaseOperationException;

    boolean update(T entity) throws DatabaseOperationException;

    boolean deleteById(ID id) throws DatabaseOperationException;
}
