package com.fooddelivery.controller;

import com.fooddelivery.dao.AddressDAO;
import com.fooddelivery.dao.impl.AddressDAOImpl;
import com.fooddelivery.model.Address;
import com.fooddelivery.model.User;
import com.fooddelivery.util.JsonUtil;
import com.fooddelivery.util.LocationUtil;
import com.fooddelivery.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Updates active delivery location/GPS in HTTP Session and optionally saves
 * a new delivery address into the user's MySQL Address Book.
 */
@WebServlet("/location")
public class LocationServlet extends HttpServlet {

    private final AddressDAO addressDAO = new AddressDAOImpl();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(true);
        User loggedUser = (User) session.getAttribute("loggedUser");
        String action = req.getParameter("action");

        String city = ValidationUtil.trimOrNull(req.getParameter("city"));
        String area = ValidationUtil.trimOrNull(req.getParameter("area"));
        double lat = parseDoubleOrNaN(req.getParameter("lat"));
        double lng = parseDoubleOrNaN(req.getParameter("lng"));

        try {
            if ("selectAddress".equals(action) && loggedUser != null) {
                int addressId = ValidationUtil.parseInt(req.getParameter("addressId"), -1);
                Address addr = addressDAO.getAddressById(addressId);
                if (addr != null && addr.getUserId() == loggedUser.getUserId()) {
                    addressDAO.setDefaultAddress(loggedUser.getUserId(), addressId);
                    city = addr.getCity();
                    area = !ValidationUtil.isBlank(addr.getLandmark()) ? addr.getLandmark() : addr.getStreetAddress();
                    if (area.length() > 28) area = area.substring(0, 28) + "...";
                    if (addr.getLat() != null && addr.getLng() != null) {
                        lat = addr.getLat();
                        lng = addr.getLng();
                    }
                }
            } else if ("saveAddress".equals(action) && loggedUser != null) {
                String label = ValidationUtil.trimOrNull(req.getParameter("label"));
                String street = ValidationUtil.trimOrNull(req.getParameter("streetAddress"));
                String landmark = ValidationUtil.trimOrNull(req.getParameter("landmark"));
                String state = ValidationUtil.trimOrNull(req.getParameter("state"));
                String postal = ValidationUtil.trimOrNull(req.getParameter("postalCode"));
                if (!ValidationUtil.isBlank(street) && !ValidationUtil.isBlank(city)) {
                    double[] fallback = LocationUtil.resolveCityFallbackCoords(landmark != null ? landmark : street, city);
                    double addrLat = Double.isNaN(lat) ? fallback[0] : lat;
                    double addrLng = Double.isNaN(lng) ? fallback[1] : lng;
                    lat = addrLat;
                    lng = addrLng;

                    Address a = new Address();
                    a.setUserId(loggedUser.getUserId());
                    a.setLabel(ValidationUtil.isBlank(label) ? "Home" : label);
                    a.setStreetAddress(street);
                    a.setLandmark(landmark);
                    a.setCity(city);
                    a.setState(ValidationUtil.isBlank(state) ? "Karnataka" : state);
                    a.setPostalCode(ValidationUtil.isBlank(postal) ? "560001" : postal);
                    a.setLat(addrLat);
                    a.setLng(addrLng);
                    a.setDefaultAddress(true);
                    addressDAO.addAddress(a);
                    area = !ValidationUtil.isBlank(landmark) ? landmark : street;
                    if (area.length() > 28) area = area.substring(0, 28) + "...";
                    session.setAttribute("flashSuccess", "Delivery address saved with map pin!");
                }
            }
        } catch (SQLException e) {
            session.setAttribute("flashError", "Could not save address: " + e.getMessage());
        }

        if (ValidationUtil.isBlank(city)) city = "Bengaluru";
        if (ValidationUtil.isBlank(area)) area = city;
        if (Double.isNaN(lat) || Double.isNaN(lng)) {
            double[] fallback = LocationUtil.resolveCityFallbackCoords(area, city);
            lat = fallback[0];
            lng = fallback[1];
        }

        session.setAttribute("activeCity", city);
        session.setAttribute("activeArea", area);
        session.setAttribute("userLat", lat);
        session.setAttribute("userLng", lng);

        boolean isAjax = "1".equals(req.getParameter("ajax"))
                || "XMLHttpRequest".equals(req.getHeader("X-Requested-With"));

        if (isAjax) {
            resp.setContentType("application/json;charset=UTF-8");
            resp.getWriter().write("{"
                    + "\"ok\":true,"
                    + "\"city\":" + JsonUtil.quote(city) + ","
                    + "\"area\":" + JsonUtil.quote(area) + ","
                    + "\"lat\":" + lat + ","
                    + "\"lng\":" + lng
                    + "}");
            return;
        }

        String referer = req.getHeader("Referer");
        resp.sendRedirect((referer != null && !referer.isBlank()) ? referer : (req.getContextPath() + "/restaurants"));
    }

    private double parseDoubleOrNaN(String val) {
        if (ValidationUtil.isBlank(val)) return Double.NaN;
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
