package com.fooddelivery.dao;

import com.fooddelivery.model.Address;
import java.sql.SQLException;
import java.util.List;

public interface AddressDAO {
    int addAddress(Address address) throws SQLException;
    List<Address> getAddressesByUserId(int userId) throws SQLException;
    Address getAddressById(int addressId) throws SQLException;
    boolean setDefaultAddress(int userId, int addressId) throws SQLException;
    boolean deleteAddress(int addressId, int userId) throws SQLException;
}
