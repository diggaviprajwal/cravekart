package com.fooddelivery.dao;

import com.fooddelivery.model.User;
import java.sql.SQLException;
import java.util.List;

public interface UserDAO {
    int createUser(User user) throws SQLException;
    User findById(int userId) throws SQLException;
    User findByEmail(String email) throws SQLException;
    User findByPhone(String phone) throws SQLException;
    User findByGoogleSub(String googleSub) throws SQLException;
    List<User> getAllUsers() throws SQLException;
    boolean updateProfile(User user) throws SQLException;
    boolean updatePasswordHash(int userId, String newHash) throws SQLException;
    boolean markPhoneVerified(int userId) throws SQLException;
    boolean markEmailVerified(int userId) throws SQLException;
    boolean linkGoogleAccount(int userId, String googleSub) throws SQLException;
    boolean updateUserStatus(int userId, boolean active) throws SQLException;
}
