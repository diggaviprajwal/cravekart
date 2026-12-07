<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*, java.math.BigDecimal, com.fooddelivery.model.*, com.fooddelivery.util.ValidationUtil" %>
<%
    String groupCode = (String) request.getAttribute("groupCode");
    Restaurant restaurant = (Restaurant) request.getAttribute("restaurant");
    List<MenuItem> menuItems = (List<MenuItem>) request.getAttribute("menuItems");
    List<Map<String, Object>> groupItems = (List<Map<String, Object>>) request.getAttribute("groupItems");
    Integer hostUserId = (Integer) request.getAttribute("hostUserId");
    User loggedUser = (User) session.getAttribute("loggedUser");
    String ctx = request.getContextPath();
    request.setAttribute("pageTitle", "Group Order " + groupCode + " — CraveKart");
    BigDecimal groupTotal = BigDecimal.ZERO;
    if (groupItems != null) {
        for (Map<String, Object> gi : groupItems) {
            groupTotal = groupTotal.add((BigDecimal) gi.get("unitPrice"));
        }
    }
%>
<jsp:include page="/WEB-INF/views/common/header.jsp" />

<div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin:14px 0 20px">
    <div>
        <span class="status-chip status-CONFIRMED">👥 GROUP ORDER · ROOM <%= ValidationUtil.escapeHtml(groupCode) %></span>
        <h1 style="font-size:1.75rem;margin-top:6px"><%= restaurant != null ? ValidationUtil.escapeHtml(restaurant.getName()) : "Shared Kitchen" %></h1>
    </div>
    <button type="button" class="btn btn-outline btn-sm" onclick="if(navigator.clipboard)navigator.clipboard.writeText(window.location.href);showToast('Group invite link copied!','success')">🔗 Copy Invite Link</button>
</div>

<div class="checkout-layout">
    <div class="card card-pad">
        <h3 style="margin-bottom:14px">Add Your Dishes</h3>
        <div class="form-group">
            <label class="form-label">Your Name (shown to group)</label>
            <input type="text" id="groupFriendName" class="input" value="<%= loggedUser != null ? ValidationUtil.escapeHtml(loggedUser.getFullName().split(" ")[0]) : "Friend" %>">
        </div>
        <div style="display:flex;flex-direction:column;gap:10px;max-height:460px;overflow-y:auto">
            <% if (menuItems != null) {
                for (MenuItem mi : menuItems) { %>
                <div style="display:flex;justify-content:space-between;align-items:center;padding:10px;border:1px solid var(--border);border-radius:12px">
                    <div>
                        <strong><%= ValidationUtil.escapeHtml(mi.getName()) %></strong>
                        <div class="muted" style="font-size:0.8rem">₹<%= mi.getPrice() %> · <%= mi.isVeg() ? "Veg" : "Non-Veg" %></div>
                    </div>
                    <form action="<%= ctx %>/group-cart" method="post" style="margin:0" onsubmit="this.participantName.value=document.getElementById('groupFriendName').value">
                        <input type="hidden" name="action" value="addItem">
                        <input type="hidden" name="code" value="<%= ValidationUtil.escapeHtml(groupCode) %>">
                        <input type="hidden" name="itemId" value="<%= mi.getItemId() %>">
                        <input type="hidden" name="participantName" value="">
                        <button type="submit" class="btn btn-primary btn-sm">+ Add</button>
                    </form>
                </div>
            <%  }
            } %>
        </div>
    </div>

    <div class="card card-pad">
        <h3 style="margin-bottom:14px">Group Basket (<%= groupItems != null ? groupItems.size() : 0 %>)</h3>
        <% if (groupItems == null || groupItems.isEmpty()) { %>
            <div class="muted">No items added yet. Share the invite link and add dishes!</div>
        <% } else { %>
            <div style="display:flex;flex-direction:column;gap:8px;margin-bottom:16px">
                <% for (Map<String, Object> gi : groupItems) { %>
                <div style="display:flex;justify-content:space-between;padding:8px 10px;background:var(--canvas);border-radius:10px;font-size:0.88rem">
                    <div>
                        <span class="status-chip status-DELIVERED" style="font-size:0.68rem"><%= ValidationUtil.escapeHtml(String.valueOf(gi.get("participant"))) %></span>
                        <strong style="margin-left:6px"><%= ValidationUtil.escapeHtml(String.valueOf(gi.get("itemName"))) %></strong>
                    </div>
                    <strong>₹<%= gi.get("unitPrice") %></strong>
                </div>
                <% } %>
            </div>
            <div style="display:flex;justify-content:space-between;font-size:1.1rem;padding-top:10px;border-top:2px solid var(--border);margin-bottom:14px">
                <strong>Group Subtotal</strong><strong>₹<%= groupTotal %></strong>
            </div>
            <form action="<%= ctx %>/group-cart" method="post">
                <input type="hidden" name="action" value="mergeToCart">
                <input type="hidden" name="code" value="<%= ValidationUtil.escapeHtml(groupCode) %>">
                <button type="submit" class="btn btn-dark" style="width:100%">Import Group Items &amp; Checkout →</button>
            </form>
        <% } %>
    </div>
</div>

<jsp:include page="/WEB-INF/views/common/footer.jsp" />
