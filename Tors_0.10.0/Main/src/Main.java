import java.time.LocalDateTime;
import java.util.*;
import java.io.*;

/* ========================== 抽象用户 ========================== */
abstract class User implements java.io.Serializable{
    protected String name;
    protected String phone;
    protected String password;
    protected User next;
    protected String address;
    protected UserService userService;
    // 由 Main 注入
    protected final ArrayList<Order> myOrders = new ArrayList<>();

    public User(String name, String phone, String password) {
        this.name = name;
        this.phone = phone;
        this.password = password;
    }

    public void setUserService(UserService us) { this.userService = us; }

    /* 所有子类必须实现：自己跑循环 */
    public abstract void runLoop(Scanner sc);
    public abstract void printOrdersDetail();   // 详细
    public abstract void printOrdersSimple();   // 简略

    public abstract void showMenu();

    /* 工具方法，供子类复用 */
    protected int readInt(Scanner sc, String tip) {
        System.out.print(tip);
        while (!sc.hasNextInt()) {
            System.out.print("请输入数字：");
            sc.next();
        }
        int v = sc.nextInt(); sc.nextLine(); return v;
    }
    protected String readLine(Scanner sc, String tip) {
        System.out.print(tip); return sc.nextLine();
    }
    protected void pause(Scanner sc) {
        System.out.print("\n按 Enter 返回..."); sc.nextLine();
    }
    public void show(){
        System.out.println("姓名：" + name+"，手机：" + phone);
    }
    protected void printMyDetail(){
        myOrders.forEach(o -> o.printDetail(userService.getDao()));
    }
    protected void printMySimple(){
        myOrders.forEach(o -> System.out.println("订单号："+o.getOrderId()+" | 状态："+o.getStatusChinese()));
    }
    public void setNext(User u) { this.next = u; }
    public User getNext() { return next; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getPassword() { return password; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

}
/* ========================== 实体类 ========================== */
class Customer extends User implements java.io.Serializable {

    public Customer(String name, String phone, String password, String address) {
        super(name, phone, password);
        this.address = address;
    }

    @Override
    public void showMenu() {
        UserService.cleanScreen();
        System.out.println("------ 顾客系统 ------");
        System.out.println("[1] 查看我的订单");
        System.out.println("[2] 修改地址");
        System.out.println("[3] 取餐");
        System.out.println("[0] 返回上一级");
    }

    @Override
    public void runLoop(Scanner sc) {
        int c;
        do {
            showMenu();
            c = readInt(sc, "请选择：");
            switch (c) {
                case 1 -> listMyOrders();
                case 2 -> selectLockerAddress(sc);
                case 3 -> pickupMeal(sc);
            }
            if (c != 0) pause(sc);
            UserService.cleanScreen();
        } while (c != 0);
    }

    /* ========== 业务 ========== */
    @Override
    public void printOrdersDetail(){ printMyDetail(); }
    @Override
    public void printOrdersSimple(){ printMySimple(); }
    private void selectLockerAddress(Scanner sc){
        System.out.println("\n=== 可选外卖柜地址 ===");
        int idx=1;
        for(Locker p=userService.getDao().getLockerList().getHead();p!=null;p=p.getNext()){
            System.out.printf("[%02d] %s%n",idx++,p.getAddress());
        }
        System.out.println("当前地址：" + address);
        int n=readInt(sc,"请输入序号（0取消）：");
        if(n==0) return;
        Locker choose=userService.getDao().getLockerList().getHead();
        for(int i=1;i<n&&choose!=null;i++) {
            choose = choose.getNext();
        }
        if(choose==null){
            System.out.println("序号无效");return;
        }
        this.address=choose.getAddress();
        System.out.println("已切换收货地址为："+address);
    }
    private void listMyOrders() {
        if(myOrders.isEmpty()){ System.out.println("暂无订单"); return;}
        printOrdersDetail();    // 目前全部订单，可按 customer 过滤
    }


    private void pickupMeal(Scanner sc) {
        Locker locker = userService.getDao().getLockerList()
                .findByAddress(this.address);
        if (locker == null) {
            System.out.println("该地址暂无取餐柜！");
            return;
        }

        System.out.println("\n=== 订单配送情况 ===");

        // 收集已送达和未送达的订单
        List<Order> deliveredOrders = new ArrayList<>();
        List<Order> undeliveredOrders = new ArrayList<>();

        for (Order order : myOrders) {
            // 首先检查订单是否已完成且已取餐（餐格为空）
            if (order.getStatus() == OrderStatus.FINISHED) {
                // 检查该订单是否在柜子中有对应的餐格
                LockerCell cell = locker.findCellByCustomer(this.phone);

                // 重要：只有当找到餐格且订单号匹配时，才算已送达未取餐
                if (cell != null && order.getOrderId().equals(cell.getOrderId())) {
                    // 订单已完成且有餐格，说明已送达未取餐
                    deliveredOrders.add(order);
                } else {
                    // 订单已完成但没有餐格，说明已取餐或未送达
                    // 这里我们不显示已取餐的订单
                    // 可以添加一个标记来区分已取餐的订单
                    System.out.println("  订单号：" + order.getOrderId() + " - 状态：已取餐");
                }
            } else {
                // 其他状态的订单（CREATED, WAIT_PICK, DELIVERING）
                undeliveredOrders.add(order);
            }
        }

        // 显示未送达的订单
        if (!undeliveredOrders.isEmpty()) {
            System.out.println("\n【未送达订单】");
            for (Order order : undeliveredOrders) {
                System.out.println("  订单号：" + order.getOrderId() + " - 状态：" + order.getStatusChinese());
            }
        }

        // 显示已送达但未取餐的订单
        if (!deliveredOrders.isEmpty()) {
            System.out.println("\n【已送达未取餐订单】");
            for (Order order : deliveredOrders) {
                LockerCell cell = locker.findCellByCustomer(this.phone);
                if (cell != null && order.getOrderId().equals(cell.getOrderId())) {
                    System.out.println("  订单号：" + order.getOrderId() + " - 餐格：" + cell.getCellId());
                }
            }
            // 让用户选择取餐
            String orderId = readLine(sc, "\n请输入要取餐的订单号（直接回车取消）：");
            if (orderId.isBlank()) {
                System.out.println("已取消取餐");
                return;
            }
            // 验证订单是否在已送达列表中
            boolean isValidOrder = false;
            Order selectedOrder = null;
            for (Order order : deliveredOrders) {
                if (order.getOrderId().equals(orderId)) {
                    isValidOrder = true;
                    selectedOrder = order;
                    break;
                }
            }

            if (!isValidOrder) {
                System.out.println("订单号无效或该订单尚未送达/已取餐！");
                return;
            }

            // 查找对应的餐格
            LockerCell cell = locker.findCellByCustomer(this.phone);
            if (cell == null || !orderId.equals(cell.getOrderId())) {
                System.out.println("该订单的餐品暂未存放入柜！");
                return;
            }
            System.out.println("订单号：" + selectedOrder.getOrderId() + " 餐格编号：" + cell.getCellId());
            locker.printLockerStatus(cell);
            // 确认取餐
            String confirm = readLine(sc, "确认取餐？(y/n)：");
            if ("y".equalsIgnoreCase(confirm)) {
                boolean ok = cell.pickupMeal(this.phone);
                System.out.println(ok ? "取餐成功！" : "取餐失败！");
            } else {
                System.out.println("已取消取餐");
            }
        } else {
            System.out.println("\n暂无已送达的餐品！");
        }
    }
}

class Merchant extends User implements java.io.Serializable {
    @Override
    public void printOrdersDetail() {
        printMyDetail();
    }

    @Override
    public void printOrdersSimple() {
        printMySimple();
    }

    public Merchant(String name, String phone, String password, String address) {
        super(name, phone, password);
        this.address = address;
    }

    @Override
    public void show() {
        System.out.println("姓名：" + name + "，手机：" + phone + "，地址：" + address);
    }

    @Override
    public void showMenu() {
        UserService.cleanScreen();
        System.out.println("------ 商家系统 ------");
        System.out.println("[1] 添加订单");
        System.out.println("[2] 查看订单");
        System.out.println("[3] 修改订单地址");
        System.out.println("[4] 删除订单");
        System.out.println("[0] 返回上一级");
    }

    @Override
    public void runLoop(Scanner sc) {
        int c;
        do {
            showMenu();
            c = readInt(sc, "请选择：");
            switch (c) {
                case 1 -> createOrder(sc);
                case 2 -> printOrdersSimple();
                case 3 -> changeOrder(sc);
                case 4 -> {
                    printOrdersSimple();
                    deleteOrder(sc);
                }
            }
            if(c!=0){
                pause(sc);
            }
        } while (c != 0);
    }

    /* ========== 业务 ========== */
    private void changeOrder(Scanner sc) {
        printOrdersSimple();
        String oid = readLine(sc, "请输入您要修改的订单号（直接回车返回上一节）:");
        while (!oid.isBlank()) {
            Order o = userService.findOrder(oid);
            if (o == null) {
                System.out.println("订单号不存在！");
                return;
            }
            if (o.getStatus() != OrderStatus.WAIT_PICK) {
                //仅支持修改待接单的订单
                System.out.println("该订单状态无法修改！");
                return;
            }
            selectLockerAddress(sc, o);
            printOrdersSimple();
            oid = readLine(sc, "请输入您要修改的订单号（直接回车返回上一节）:");
        }
    }
    private void selectLockerAddress(Scanner sc, Order o) {
        System.out.println("\n=== 可选外卖柜地址 ===");
        int idx=1;
        for(Locker p=userService.getDao().getLockerList().getHead();p!=null;p=p.getNext()){
            System.out.printf("[%02d] %s%n",idx++,p.getAddress());
        }
        System.out.println("当前地址：" + o.getAddress());
        int n=readInt(sc,"请输入序号（0取消）：");
        if(n==0) {
            return;
        }
        Locker choose=userService.getDao().getLockerList().getHead();
        for(int i=1;i<n&&choose!=null;i++) {
            choose = choose.getNext();
        }
        if(choose==null){
            System.out.println("序号无效");return;
        }
        o.setAddress(choose.getAddress());
        System.out.println("已切换收货地址为："+o.getAddress());
    }
    private void createOrder(Scanner sc) {
        String phone = readLine(sc, "输入买家手机号(直接回车返回上一页)：");
        if(phone.isBlank()){
            return;
        }
        while (!userService.phoneExists(1, phone)) {
            System.out.println("该手机号不存在！请重新输入");
            phone = readLine(sc, "输入买家手机号(直接回车返回上一页)：");
            if(phone.isBlank()){
                return;
            }
        }
        Order o = userService.createOrder(this, phone);
        if (o != null) {
            o.setStatus(OrderStatus.WAIT_PICK);
            System.out.println("创建成功！订单号：" + o.getOrderId() + "，状态：等待接单");
        } else {
            System.out.println("创建失败！");
        }
    }


    private void deleteOrder(Scanner sc) {
        while(true) {
            String oid = readLine(sc, "输入要删除的订单号(按下回车返回)：");
            if (oid.isBlank()) {
                return;
            }
            Order o = userService.removeOrder(oid);
            myOrders.remove(o);
            System.out.println(o == null ? "订单号不存在！" : "订单已删除！");
        }
    }
}

class DeliveryMan extends User implements java.io.Serializable {
    public void printOrdersDetail(){
        if(myOrders.isEmpty()){
            System.out.println("您还未接任何订单");
        }
    myOrders.stream()
            .filter(o->o.getStatus()!=OrderStatus.FINISHED)
            .forEach(o->o.printDetail(userService.getDao()));
}
    public void printOrdersSimple(){
        if(myOrders.isEmpty()){
            System.out.println("您还未接任何订单");
        }
        myOrders.stream()
                .filter(o->o.getStatus()!=OrderStatus.FINISHED)
                .forEach(o->System.out.println("订单号："+o.getOrderId()
                        +" | 取餐地址："+o.getMerchant().address
                        +" | 收货地址："+o.getAddress()+"\n买家："+o.getCustomer().getName()+" 电话："+o.getCustomer().getPhone())
                );
    }
    public DeliveryMan(String name, String phone, String password) {
        super(name, phone, password);
        this.address = "未填写";
    }

    @Override
    public void showMenu() {
        userService.cleanScreen();
        System.out.println("------ 配送员系统 ------");
        System.out.println(" [1] 接单");
        System.out.println(" [2] 查看订单列表");
        System.out.println(" [3] 存餐");
        System.out.println(" [0] 返回上一级");
    }

    @Override
    public void runLoop(Scanner sc) {
        int c;
        do {
            showMenu();
            System.out.print("请选择：");
            c = readInt(sc);
            switch (c) {
                case 1 -> takeOrder(sc);
                case 2 -> printOrdersSimple();
                case 3 -> storeMeal(sc);
            }
            if (c != 0) pause(sc);
        } while (c != 0);
    }

    /* ========== 业务动作 ========== */
    public void takeOrder(Scanner sc) {
        userService.cleanScreen();
        System.out.println("---- 接单 ----");
        System.out.println("可接订单列表：");
        Boolean ok = userService.listOrder(true);
        while (ok) {
            String orderId = readLine(sc, "请输入要接单的订单号(点击回车返回)：");
            if (orderId.isBlank()) {
                return;
            }
            Order o = userService.findOrder(orderId);
            if (o == null) {
                System.out.println("订单不存在！");
                return;
            }
            if (o.getStatus() != OrderStatus.WAIT_PICK) {
                System.out.println("订单状态不是‘等待接单’，当前：" + o.getStatusChinese());
                return;
            }
            System.out.println("取餐地址：" + o.getMerchant().getAddress());
            System.out.println("送餐地址：" + o.getAddress());
            String confirm = readLine(sc, "确认接单？(y/n)：");
            if ("y".equalsIgnoreCase(confirm)) {
                Boolean yes = userService.receiveOrder(this, orderId);
                myOrders.add(o);
                if (yes) System.out.println("接单成功！");
            }
            userService.cleanScreen();
            System.out.println("---- 接单 ----");
            System.out.println("可接订单列表：");
            ok = userService.listOrder(true);
        }
    }


    public void storeMeal(Scanner sc) {
        if(myOrders.isEmpty()){
            System.out.println("没有可存餐的订单！");
            return;
        }
        this.printOrdersSimple();
        String orderId = readLine(sc, "请输入要存餐的订单号：");
        Order o = userService.findOrder(orderId);
        if (o == null) {
            System.out.println("订单不存在！");
            return;
        }
        if (o.getStatus() != OrderStatus.DELIVERING) {
            System.out.println("订单状态不是‘配送中’，无法存餐！当前：" + o.getStatusChinese());
            return;
        }
        Locker locker = userService.getDao().getLockerList().findByAddress(o.getAddress());
        if (locker == null) {
            System.out.println("系统中暂无对应地址的取餐柜，存餐失败！");
            return;
        }
        if (locker.storeMeal(o)) {
            o.setTargetLocker(locker);
            locker.printLockerStatus(o.getCell());
            String confirm = readLine(sc, "确认存餐？(y/n)：");
            if ("y".equalsIgnoreCase(confirm)) {
                myOrders.remove(o);
                o.setStatus(OrderStatus.FINISHED);
                System.out.println("存餐成功！柜格：" + o.getCell().getCellId()
                        + "  地址：" + locker.getAddress());
            }
        } else {
            System.out.println("存餐失败！");
        }
    }

    /* ---- 小工具，直接复用 Main 的实现 ---- */
    private static int readInt(Scanner sc) {
        while (!sc.hasNextInt()) {
            System.out.print("请输入数字：");
            sc.next();
        }
        int v = sc.nextInt();
        sc.nextLine();
        return v;
    }
}
class  Admin extends User implements java.io.Serializable {
    @Override
    public void printOrdersDetail(){
        OrderF.listOrder();   // 总活跃池
    }
    @Override
    public void printOrdersSimple(){
        OrderF.listOrder();
    }
    public Admin(String name, String phone, String password) {
        super(name, phone, password);
    }

    @Override
    public void showMenu() {
        userService.cleanScreen();
        System.out.println("------ 管理员系统 ------");
        System.out.println(" [1] 管理用户");
        System.out.println(" [2] 管理取餐柜");
        System.out.println(" [3] 管理订单");
        System.out.println(" [0] 返回上一级");
    }

    @Override
    public void runLoop(Scanner sc) {
        int c;
        do {
            showMenu();
            c = readInt(sc, "请选择：");
            switch (c) {
                case 1 -> manageUsers(sc);
                case 2 -> manageLockers(sc);
                case 3 -> manageOrders(sc);
            }
            if (c != 0) pause(sc);
        } while (c != 0);
    }

    /* ========== 业务 ========== */
    private void manageUsers(Scanner sc) {
        int choice;
        do {
            userService.cleanScreen();
            System.out.println("------ 管理用户 ------");
            System.out.println(" [1] 添加用户");
            System.out.println(" [2] 删除用户");
            System.out.println(" [3] 修改用户信息");
            System.out.println(" [0] 返回");
            choice = readInt(sc, "请选择：");

            switch (choice) {
                case 1 ->{
                    userService.cleanScreen();
                    System.out.println("------ 添加用户 ------");
                    System.out.println(" [1] 顾客 \n [2] 配送员 \n [3] 商家 \n [4] 管理员 \n [0] 返回");
                    int role = readInt(sc,"请选择您要添加的用户类型：");
                    while(role>=1 && role <=4){
                        String phone;
                        while (true) {
                            phone = readLine(sc,"手机号(直接回车返回)：");
                            if (phone.isBlank()) {return;}
                            if (userService.phoneExists(role, phone)) { System.out.println("手机号已存在！"); continue; }
                            break;
                        }
                        String name = readLine(sc,"姓名：");
                        String pwd  = readLine(sc,"密码：");
                        boolean ok =false;
                        if(role==4){
                            Admin a = new Admin(name, phone, pwd);
                            userService.getDao().getAdminList().add(a);
                            ok = true;
                            userService.flush();
                        }
                        else {
                            if (role == 3) {
                                String address = readLine(sc, "店铺地址：");
                                ok = userService.register(role, phone, name, pwd, address);
                            } else {
                                ok = userService.register(role, phone, name, pwd, "");
                            }
                        }
                        System.out.println(ok ? "添加成功！" : "添加失败！");
                        pause(sc);
                        System.out.println("[1] 顾客 \n[2] 配送员 \n[3] 商家 \n[4] 管理员 \n[0] 返回");
                        role = readInt(sc,"请选择您要添加的用户类型：");
                    }

                }
                case 2 -> {
                    removeUser(sc);
                }
                case 3 -> {
                    modifyUser(sc);
                }

            }
            if (choice != 0) pause(sc);
        } while (choice != 0);
    }
public void removeUser(Scanner sc) {
        userService.cleanScreen();
        System.out.println("------ 删除用户 ------");
        System.out.println(" [1] 顾客 \n [2] 配送员 \n [3] 商家 \n [4] 管理员 \n [0] 退出");
        int role = readInt(sc, "请选择：");
        while (role >= 1 && role <= 4) {
            if (role == 1) {
                userService.getDao().getCustomerList().list();
            } else if (role == 2) {
                userService.getDao().getDeliveryManList().list();
            } else if (role == 3) {
                userService.getDao().getMerchantList().list();
            } else if (role == 4) {
                userService.getDao().getAdminList().list();
            }
            System.out.println("请输入要删除的用户手机号：");
            String phone = sc.nextLine();
            userService.removeUser(role, phone);
            if (role != 0) pause(sc);
            System.out.println("请输入要删除的用户类型：");
            System.out.println(" [1] 顾客 \n [2] 配送员 \n [3] 商家 \n [4] 管理员 \n [0] 退出");
            role = readInt(sc, "请选择：");
        }
}

    private void manageLockers(Scanner sc) {
        userService.cleanScreen();
        System.out.println("------ 管理取餐柜 ------");
        System.out.println(" [1] 添加外卖柜");
        System.out.println(" [2] 查看外卖柜");
        System.out.println(" [3] 清除过期餐格");
        System.out.println(" [4] 删除外卖柜");
        System.out.println(" [0] 返回");
        int c = readInt(sc, "请选择：");
        while(c>=1 && c<=3) {
            switch (c) {
                case 1 -> {
                    String address = readLine(sc, "输入柜地址：");
                    boolean ok = userService.addLocker(address);
                    if(ok){
                        System.out.println( "添加成功！");
                        userService.flush();
                    }

                }
                case 2 -> {
                    userService.getDao().getLockerList().list();
                    while (true) {
                        String lid = readLine(sc, "输入柜ID查看详情（回车跳过）：");
                        if (lid.isBlank()) return;
                        Locker locker = userService.getDao().getLockerList().findById(lid);
                        if (locker == null) {
                            System.out.println("柜ID 不存在！");
                            return;
                        }
                        locker.printLockerStatus();
                        locker.printOccupiedCellsInfo();
                    }

                }
                case 3 -> {
                    userService.getDao().getLockerList().list();
                    String lid = readLine(sc, "输入柜ID清除过期餐格/输入“All”清除所有过期餐格（回车跳过）：");
                    if (lid.isBlank()) return;
                    Locker locker = userService.getDao().getLockerList().findById(lid);
                    LockerList ll = userService.getDao().getLockerList();
                    Locker l = ll.getHead();
                    if (lid.equalsIgnoreCase("All")|| lid.equalsIgnoreCase("all")) {
                        while (l != null) {
                            System.out.println("正在处理柜：" + l.getLockerId());
                            int cleared = userService.clearExpiredCells(l);
                            System.out.println("已清除过期餐格数量：" + cleared);
                            l = l.getNext();
                        }
                    }
                    if (locker == null) {
                        System.out.println("柜ID 不存在！");
                        return;
                    }
                    int cleared = userService.clearExpiredCells(locker);
                    System.out.println("已清除过期餐格数量：" + cleared);
                }
                case 4 -> {
                    userService.getDao().getLockerList().list();
                    String lid = readLine(sc, "输入要删除的柜ID（回车跳过）：");
                    if (lid.isBlank()) return;
                    boolean removed = userService.getDao().getLockerList().remove(lid);
                    System.out.println(removed ? "删除成功！" : "柜ID不存在！");
                }
                case 0 -> {
                    // 返回上级菜单
                    return;
                }
                default -> {
                    System.out.println("无效选项！");
                }
            }
        }
    }


    private void manageOrders(Scanner sc) {
        while(true) {
            System.out.println("------ 未完成订单 ------");
            userService.listOrder();
            OrderF.listUsedOrder();
            System.out.println("\n[1] 查看订单详情");
            System.out.println("[2] 删除订单");
            System.out.println("[0] 返回");
            int choice = readInt(sc, "请选择：");
            if (choice == 1) {
                String oid = readLine(sc, "输入订单号查看详情：");
                OrderF.printOrderDetail(oid, userService.getDao());
            } else if (choice == 2) {
                String oid = readLine(sc, "输入要删除的订单号：");
                Order o = userService.removeOrder(oid);
                System.out.println(o == null ? "订单号不存在！" : "订单已删除！");
            }
            if (choice != 0) {
                pause(sc);
            } else {
                return;
            }
        }
    }
    public void modifyUser(Scanner sc) {
        userService.cleanScreen();
        System.out.println("------ 修改用户信息 ------");
        System.out.println(" [1] 顾客 \n [2] 配送员 \n [3] 商家 \n [4] 管理员 \n [0] 退出");
        int role = readInt(sc, "请选择用户类型：");

        while (role >= 1 && role <= 4) {
            // 显示当前用户列表
            switch (role) {
                case 1 -> userService.getDao().getCustomerList().list();
                case 2 -> userService.getDao().getDeliveryManList().list();
                case 3 -> userService.getDao().getMerchantList().list();
                case 4 -> userService.getDao().getAdminList().list();
            }

            String phone = readLine(sc, "请输入要修改的用户手机号：");
            if (phone.isBlank()) {
                System.out.println("手机号不能为空！");
            } else {
                boolean found = false;
                switch (role) {
                    case 1: {
                        Customer customer = userService.getDao().getCustomerList().findByPhone(phone);
                        if (customer != null) {
                            modifyUserInfo(sc, customer);
                            found = true;
                        }
                        break;
                    }
                    case 2: {
                        DeliveryMan deliveryMan = userService.getDao().getDeliveryManList().findByPhone(phone);
                        if (deliveryMan != null) {
                            modifyUserInfo(sc, deliveryMan);
                            found = true;
                        }
                        break;
                    }
                    case 3: {
                        Merchant merchant = userService.getDao().getMerchantList().findByPhone(phone);
                        if (merchant != null) {
                            modifyUserInfo(sc, merchant);
                            found = true;
                        }
                        break;
                    }
                    case 4: {
                        Admin admin = userService.getDao().getAdminList().findByPhone(phone);
                        if (admin != null) {
                            modifyUserInfo(sc, admin);
                            found = true;
                        }
                        break;
                    }
                }

                if (!found) {
                    System.out.println("未找到该手机号的用户！");
                }
            }

            if (role != 0) pause(sc);
            System.out.println("请选择要修改的用户类型：");
            System.out.println(" [1] 顾客 \n [2] 配送员 \n [3] 商家 \n [4] 管理员 \n [0] 退出");
            role = readInt(sc, "请选择：");
        }
    }

    // 统一的修改用户信息方法
    private void modifyUserInfo(Scanner sc, User user) {
        System.out.println("当前用户信息：");
        if (user instanceof Customer  || user instanceof Merchant) {
            System.out.println("姓名：" + user.getName() + "，手机：" + user.getPhone() + "，地址：" + user.getAddress());
        } else {
            System.out.println("姓名：" + user.getName() + "，手机：" + user.getPhone());
        }

        if (user instanceof Admin|| user instanceof DeliveryMan) {
            System.out.println("\n[1] 修改姓名\n[2] 修改密码\n[0] 返回");
        } else {
            System.out.println("\n[1] 修改姓名\n[2] 修改密码\n[3] 修改地址\n[0] 返回");
        }

        int choice = readInt(sc, "请选择要修改的项目：");

        switch (choice) {
            case 1: {
                String newName = readLine(sc, "请输入新姓名：");
                if (!newName.isBlank()) {
                    user.name = newName;
                    System.out.println("姓名修改成功！");
                } else {
                    System.out.println("姓名不能为空！");
                }
                break;
            }
            case 2: {
                String newPwd = readLine(sc, "请输入新密码：");
                if (!newPwd.isBlank()) {
                    user.password = newPwd;
                    System.out.println("密码修改成功！");
                } else {
                    System.out.println("密码不能为空！");
                }
                break;
            }
            case 3: {
                // 只有顾客和商家可以修改地址
                if (user instanceof Customer || user instanceof Merchant) {
                    String newAddress = readLine(sc, "请输入新地址：");
                    if (!newAddress.isBlank()) {
                        user.address = newAddress;
                        System.out.println("地址修改成功！");
                    } else {
                        System.out.println("地址不能为空！");
                    }
                } else {
                    System.out.println("该用户类型不能修改地址！");
                }
                break;
            }
            case 0:
                return;
            default:
                System.out.println("无效选项！");
        }
    }

}

/* ======================= 订单状态枚举 ======================= */
enum OrderStatus {
    CREATED,    // 商家刚创建
    WAIT_PICK,  // 等待配送员接单
    DELIVERING, // 配送中
    FINISHED    // 已完成
}


/* ========================== 链表包装 ========================== */
class CustomerList implements java.io.Serializable {
    private Customer head;
    private Customer tail;
    public CustomerList() {
        head = new Customer(null, null, null, null);
        head.next = null;
        tail = head;

    }
    public void add(Customer c) {
        tail.next = c;
        tail = c;
    }
    public Boolean remove(String phone) {
        Customer p = (Customer)head.next;
        Customer pre = (Customer)head;
        for (p = (Customer)head.next; p != null; p = (Customer) p.next) {
            if (p.phone.equals(phone)) {
                pre.next = p.next;
                if (p == tail) {
                    tail = pre;
                }
                return true;
            }
            pre = p;
        }
        return false;
    }
    public Customer findByPhone(String phone) {
        for (Customer p = (Customer) head.next; p != null; p = (Customer) p.next) {
            if (p.phone.equals(phone)) {
                return p;
            }
        }
        return null;
    }
    public boolean phoneExists(String phone) { return findByPhone(phone) != null; }
    public void list() {
        System.out.println("顾客：");
        for (Customer p = (Customer)head.next; p != null; p = (Customer) p.next) {
            p.show();
        }
    }
}

class MerchantList implements java.io.Serializable {
    private Merchant head;
    private Merchant tail;
    public MerchantList() {
        head = new Merchant(null, null, null, null);
        head.next = null;
        tail = head;
    }
    public void add(Merchant m) {
        tail.next = m;
        tail = m;
    }
    public Boolean remove(String phone) {
        Merchant p = (Merchant)head.next;
        Merchant pre = (Merchant)head;
        for (p = (Merchant)head.next; p != null; p = (Merchant) p.next) {
            if (p.phone.equals(phone)) {
                pre.next = p.next;
                if (p == tail) {
                    tail = pre;
                }
                return true;
            }
            pre = p;
        }
        return false;
    }
    public Merchant findByPhone(String phone) {
        for (Merchant p = (Merchant) head.next; p != null; p = (Merchant) p.next) {
            if (p.phone.equals(phone)) {
                return p;
            }
        }
        return null;
    }
    public boolean phoneExists(String phone) { return findByPhone(phone) != null; }
    public void list() {
        System.out.println("商家：");
        for (Merchant p = (Merchant) head.next; p != null; p = (Merchant) p.next) {
            p.show();
        }
    }
}

class DeliveryManList  implements java.io.Serializable{
    private DeliveryMan head;
    private DeliveryMan tail;
    public DeliveryManList() {
        head = new DeliveryMan(null, null, null);
        head.next = null;
        tail = head;
    }

    public void add(DeliveryMan d) {
        tail.next = d;
        tail = d;
    }
    public Boolean remove(String phone) {
        DeliveryMan p = (DeliveryMan)head.next;
        DeliveryMan pre = (DeliveryMan)head;
        for (p = (DeliveryMan)head.next; p != null; p = (DeliveryMan) p.next) {
            if (p.phone.equals(phone)) {
                pre.next = p.next;
                if (p == tail) {
                    tail = pre;
                }
                return true;
            }
            pre = p;
        }
        return false;
    }
    public DeliveryMan findByPhone(String phone) {
        for (DeliveryMan p = (DeliveryMan) head.next; p != null; p = (DeliveryMan) p.next) {
            if (p.phone.equals(phone)) {
                return p;
            }
        }
        return null;
    }
    public boolean phoneExists(String phone) { return findByPhone(phone) != null; }
    public void list() {
        System.out.println("配送员：");
        for (DeliveryMan p = (DeliveryMan) head.next; p != null; p = (DeliveryMan) p.next) {
            p.show();
        }
    }
}

class AdminList implements java.io.Serializable {
    private Admin head;
    private Admin tail;
    public AdminList() {
        head = new Admin(null,null,null);
        head.next = null;
        tail = head;
    }
    public void add(Admin a) {
        tail.next = a;
        tail = a;
    }
    public Admin findByPhone(String phone) {
        for (Admin p = (Admin)head.next; p != null; p = (Admin) p.next) {
            if (p.phone.equals(phone)) {
                return p;
            }
        }
        return null;
    }
    public Boolean remove(String  phone){
        Admin p = (Admin)head.next;
        Admin pre = (Admin)head;
        for (p = (Admin)head.next; p != null; p = (Admin) p.next) {
            if (p.phone.equals(phone)) {
                pre.next = p.next;
                if (p == tail) {
                    tail = pre;
                }
                return true;
            }
            pre = p;
        }
        return false;
    }
    public boolean phoneExists(String phone) {
        return findByPhone(phone) != null;
    }
    public void list() {
        System.out.println("管理员：");
        for (Admin p = (Admin)head.next; p != null; p = (Admin) p.next) {
            p.show();
        }
    }
}
/* ======================= 新订单实体 ======================= */
class Order implements java.io.Serializable {
    // 订单要送达的柜
    private Locker targetLocker;
    private LockerCell cell;
    private String  orderId;
    private Customer  customer;
    private Merchant merchant;
    private DeliveryMan deliveryMan;
    private OrderStatus status;
    public Order next;
    private String address;
    public Order(String orderId, Customer  customer, Merchant merchant) {
        this.orderId = orderId;
        this.customer = customer;
        this.merchant = merchant;
        this.status = OrderStatus.CREATED;
    }
    public String getAddress() {
        return address;
    }
    public void setAddress(String address) {
        this.address = address;
    }
    public Locker getTargetLocker() {
        return targetLocker;
    }
    public void   setTargetLocker(Locker locker) {
        this.targetLocker = locker;
    }
    public LockerCell getCell(){
        return cell;
    }
    public String getOrderId() { return orderId; }
    public Customer getCustomer() { return customer; }
    public String getCustomerPhone() { return customer.getPhone(); }

    public Merchant getMerchant() { return merchant; }
    public DeliveryMan getDeliveryMan() { return deliveryMan; }
    public OrderStatus getStatus() { return status; }

    public void setDeliveryMan(DeliveryMan d) { this.deliveryMan = d; }
    public void setCell(LockerCell cell){
        this.cell = cell;
    }
    public void setLocker(Locker locker){
        this.targetLocker = locker;
    }
    public Locker getLocker() {
        return targetLocker;
    }

    /* 关键钩子：一旦变成 FINISHED 就自动归档 */
    public void setStatus(OrderStatus s) {
        this.status = s;
        if (s == OrderStatus.FINISHED) {
            OrderF.moveToFinished(this.orderId);
        }
    }

    public String getStatusChinese() {
        return switch (status) {
            case CREATED -> "已创建";
            case WAIT_PICK -> "等待外卖员接单";
            case DELIVERING -> "配送中";
            case FINISHED -> "已完成";
            default -> "未知状态";
        };
    }

    public void printDetail(UserDao dao) {
        System.out.println("---------- 订单详情 ----------");
        System.out.print("订单号：" + orderId);
        System.out.println("  |状态：" + getStatusChinese()+"地址："+address);
        System.out.println("买家：" + (customer == null ? "未知" : customer.name + " 电话：" +customer.getPhone()));
        System.out.println("商家：" + merchant.name + " 电话：" + merchant.phone+" 地址:"+merchant.address);
        System.out.println("配送员：" + (deliveryMan == null ? "暂无" : deliveryMan.name + " 电话：" + deliveryMan.phone));
    }
}
class OrderF implements java.io.Serializable {

    /* ---------- 底层数据结构 ---------- */
    private static final OrderList ORDERS     = new OrderList(); // 活跃订单
    private static final OrderList USEDORDER  = new OrderList(); // 已完成订单
    private static final Set<String> USED_IDS = new HashSet<>();
    private static final Random RAND = new Random();

    /* ---------- 供外部调用的快捷方法 ---------- */
    public static Order createOrder(Merchant merchant, Customer customer, CustomerList customers) {
        if (merchant == null) {
            System.out.println("商家信息不能为空！");
            return null;
        }
        if (customer == null) {
            System.out.println("顾客信息不能为空！");
            return null;
        }
        if (!customers.phoneExists(customer.getPhone())) {
            System.out.println("买家手机号不存在！");
            return null;
        }
        String oid = generateOrderId();
        Order o = new Order(oid, customer, merchant);
        o.setAddress(customer.getAddress());
        merchant.myOrders.add(o);
        customer.myOrders.add(o);
        ORDERS.add(o);
        return o;
    }

    public static Order findOrder(String orderId) {
        for (Order p = ORDERS.head; p != null; p = p.next) {
            if (p.getOrderId().equals(orderId)) {
                return p;
            }
        }
        return null;
    }

    public static Order removeOrder(String orderId) {
        return ORDERS.remove(orderId);
    }

    public static Boolean listOrder() {
        return ORDERS.list();
    }
    public static Boolean listOrder(Boolean i) {
        return ORDERS.list(i);
    }

    public static boolean receiveOrder(DeliveryMan deliveryMan, String orderId) {
        Order order = findOrder(orderId);
        if (order == null) {
            System.out.println("订单不存在！");
            return false;
        }
        if (order.getStatus() != OrderStatus.WAIT_PICK) {
            System.out.println("订单状态不是'等待接单'，无法接单！当前状态：" + order.getStatusChinese());
            return false;
        }
        order.setDeliveryMan(deliveryMan);
        order.setStatus(OrderStatus.DELIVERING);
        System.out.println("接单成功！订单号：" + orderId);
        return true;
    }

    public static void printOrderDetail(String orderId, UserDao dao) {
        Order o = findOrder(orderId);
        if (o == null) {
            System.out.println("订单号不存在！");
            return;
        }
        o.printDetail(dao);
    }

    /* ------ 已完成订单专用 ------ */
    public static void moveToFinished(String orderId) {
        Order o = findOrder(orderId);
        if (o == null) {
            return;
        }            // 说明已被其它线程/路径归档，忽略
        ORDERS.remove(orderId);                 // 从活跃池移除
        USEDORDER.add(o);                       // 放进已完成池
        System.out.println("订单已归档到已完成列表：" + orderId);
    }

    public static void listUsedOrder() {
        System.out.println("------ 已完成订单 ------");
        USEDORDER.list();
    }

    /* 暴露只读链表，方便界面遍历 */
    public static OrderList getOrderList() { return ORDERS; }

    /* ---------- 工具 ---------- */
    private static String generateOrderId() {
        String id;
        do {
            id = String.format("%08d", RAND.nextInt(100000000));
        } while (USED_IDS.contains(id));
        USED_IDS.add(id);
        return id;
    }
}
class OrderList implements java.io.Serializable {
    Order head;
    public void add(Order o) { o.next = head; head = o; }
    public Boolean list() {
        if (head == null) {
            System.out.println("暂无订单");
            return false;
        }
        for (Order p = head; p != null; p = p.next) {
            System.out.println("订单号：" + p.getOrderId() + " | 状态：" + p.getStatusChinese());
        }
        return true;
    }
    public Boolean list(Boolean i) {
        if(i==false) {
            return false;
        }
        i=false;
        if (head == null) {
            System.out.println("暂无可接订单");
            return false;
        }
        for (Order p = head; p != null; p = p.next) {
            if(p.getStatus()==OrderStatus.WAIT_PICK) {
                i=true;
                System.out.println("订单号：" + p.getOrderId() + " | 状态：" + p.getStatusChinese());
            }
        }
        if(i==false){
            System.out.println("暂无可接订单");
            return false;
        }
        return true;
    }
    public Order remove(String orderId) {
        Order prev = null, cur = head;
        while (cur != null && !cur.getOrderId().equals(orderId)) {
            prev = cur; cur = cur.next;
        }
        if (cur == null) {
            return null;
        }
        if (prev == null) {
            head = cur.next;
            cur.next = null;
        } else {
            prev.next = cur.next;
            cur.next = null;
        }
        return cur;
    }
}
class LockerCell implements java.io.Serializable {
    // 是否占用
    private boolean occupied;
    // 关联的订单号
    private Order order;
    // 存餐时间
    private LocalDateTime storeTime;
    // 过期时间
    private LocalDateTime expiryTime;
    //单格编号
    private String cellId;

    public LockerCell(String cellId) {
        this.cellId = cellId;
        this.occupied = false;
        this.order = null;
        this.storeTime = null;
        this.expiryTime = null;
    }
    public String getCellId(){
        return cellId;
    }
    public boolean isOccupied() { return occupied; }
    public String getOrderId() { return order.getOrderId(); }
    public String getCustomerPhone() { return order.getCustomerPhone();}
    public LocalDateTime getStoreTime() { return storeTime; }
    public LocalDateTime getExpiryTime() { return expiryTime; }

    // 存餐
    public boolean storeMeal(Order order) {
        if (occupied) {
            return false;
        }
        this.order=order;
        this.occupied = true;
        // 默认24小时过期
        this.storeTime = LocalDateTime.now();
        this.expiryTime = this.storeTime.plusHours(24);
        return true;
    }

    // 取餐
    public boolean pickupMeal(String customerPhone) {
        if (!occupied) {
            return false;
        }
        if (!this.order.getCustomerPhone().equals(customerPhone)) {
            return false;
        }
        // 清空餐格
        clearCell();
        return true;
    }

    // 清空餐格
    private void clearCell() {
        this.occupied = false;
        this.order = null;
        this.storeTime = null;
        this.expiryTime = null;
    }

    // 检查是否过期
    public boolean isExpired() {
        return occupied && LocalDateTime.now().isAfter(expiryTime);
    }

    // 获取状态符号
    public String getStatusSymbol() {
        return occupied ? "■" : "□";
    }

    // 获取状态描述
    public String getStatusChinese() {
        return occupied ? "占用" : "空";
    }

    // 打印餐格信息
    public void printInfo() {
        System.out.printf("餐格：%s | 状态：%s", this.order.getCell().getCellId(), getStatusChinese());
        if (occupied) {
            System.out.printf(" | 订单：%s | 顾客：%s(%s)", order,getOrderId(), order.getCustomer().name, order.getCustomerPhone());
            if (isExpired()) {
                System.out.print(" | 【已过期】");
            }
        }
        System.out.println();
    }

    // 打印简要信息（用于占用列表）
    public void printSimpleInfo() {
        if (occupied) {
            System.out.printf("%s: %s(%s) %s",
                    cellId, order.getCustomer().name, this.order.getCustomerPhone(),
                    isExpired() ? "【过期】" : "");
        }
    }
}
class Locker implements java.io.Serializable {
    private final String lockerId;
    private final String address;
    private final int rows = 5;
    private final int cols = 10;
    private final LockerCell[][] cells;
    private Locker next;
    public Locker(String lockerId, String address) {
        this.lockerId = lockerId;
        this.address = address;
        this.cells = new LockerCell[rows][cols];
        this.next = null;
        initializeCells();
    }

    public Locker getNext() {
        return next;
    }
    public void setNext(Locker next) {
        this.next = next;
    }

    // 初始化所有餐格为空
    private void initializeCells() {
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                String cellId = String.format("%02d-%02d", i + 1, j + 1);
                cells[i][j] = new LockerCell(cellId);
            }
        }
    }

    public String getLockerId() { return lockerId; }
    public String getAddress() { return address; }
    public LockerCell[][] getCells() { return cells; }

    // 获取指定餐格
    public LockerCell getCell(int row, int col) {
        if (row >= 1 && row <= rows && col >= 1 && col <= cols) {
            return cells[row-1][col-1];
        }
        return null;
    }

    // 根据餐格ID查找餐格
    public LockerCell findCellById(String cellId) {
        try {
            String[] parts = cellId.split("-");
            int row = Integer.parseInt(parts[0]);
            int col = Integer.parseInt(parts[1]);
            return getCell(row, col);
        } catch (Exception e) {
            return null;
        }
    }

    // 查找可用的餐格（按顺序查找）
    public LockerCell findAvailableCell() {
        Random random = new Random();
        List<LockerCell> availableCells = new ArrayList<>();

        // 收集所有可用的餐格
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                if (!cells[i][j].isOccupied()) {
                    availableCells.add(cells[i][j]);
                }
            }
        }

        // 如果没有可用餐格，返回null
        if (availableCells.isEmpty()) {
            return null;
        }

        // 随机返回一个可用餐格
        int randomIndex = random.nextInt(availableCells.size());
        return availableCells.get(randomIndex);
    }

    // 根据订单号查找餐格
//    public LockerCell findCellByOrder(String orderId) {
//        for (int i = 0; i < rows; i++) {
//            for (int j = 0; j < cols; j++) {
//                if (cells[i][j].isOccupied() &&
//                        orderId.equals(cells[i][j].getOrderId())) {
//                    return cells[i][j];
//                }
//            }
//        }
//        return null;
//    }

    // 根据顾客手机号查找餐格
    public LockerCell findCellByCustomer(String customerPhone) {
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                if (cells[i][j].isOccupied() && customerPhone.equals(cells[i][j].getCustomerPhone())) {
                    return cells[i][j];
                }
            }
        }
        return null;
    }

    /**
     * 存餐（自动分配餐格）
     * @param order 订单对象，包含需要存储的餐品信息
     * @return boolean 存储成功返回true，存储失败返回false
     */
    public boolean storeMeal(Order order) {
        LockerCell cell = findAvailableCell();
        if (cell == null) {
            System.out.println("无可用的餐格！");
            return false;
        }
        order.setCell(cell);
        return cell.storeMeal(order);
    }

    // 存餐到指定餐格
    public boolean storeMealToCell(String cellId, Order order) {
        LockerCell cell = findCellById(cellId);
        if (cell == null || cell.isOccupied()) {
            return false;
        }
        return cell.storeMeal(order);
    }

    // 取餐
    public boolean pickupMeal(String customerPhone) {
        LockerCell cell = findCellByCustomer(customerPhone);
        if (cell == null) {
            return false;
        }
        return cell.pickupMeal(customerPhone);
    }

    // 清理所有过期餐品
    public int clearExpiredCells() {
        int cleared = 0;
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                if (cells[i][j].isExpired()) {
                    // 模拟清空过期餐格
                    cells[i][j] = new LockerCell(cells[i][j].getCellId());
                    cleared++;
                }
            }
        }
        return cleared;
    }

    // 获取占用统计
    public int[] getOccupationStats() {
        int total = rows * cols;
        int occupied = 0;
        int expired = 0;

        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                if (cells[i][j].isOccupied()) {
                    occupied++;
                    if (cells[i][j].isExpired()) {
                        expired++;
                    }
                }
            }
        }

        return new int[]{total, occupied, expired};
    }

    // 图形化显示外卖柜状态
    public void printLockerStatus() {
        int[] stats = getOccupationStats();

        System.out.printf("\n====== 外卖柜 %s (%s) ======\n", lockerId, address);
        System.out.println("□-空  ■-占用");
        System.out.println("行号");

        // 打印列号
        System.out.print("   ");
        for (int j = 1; j <= cols; j++) {
            System.out.printf("%02d ", j);
        }
        System.out.println();

        // 打印每一行
        for (int i = 0; i < rows; i++) {
            System.out.printf("%02d: ", i + 1);
            for (int j = 0; j < cols; j++) {
                System.out.print(cells[i][j].getStatusSymbol() + "  ");
            }
            System.out.println();
        }

        System.out.printf("\n统计：总%d格 | 空%d格 | 占%d格",
                stats[0], stats[0] - stats[1], stats[1]);
        if (stats[2] > 0) {
            System.out.printf(" | 过期%d格", stats[2]);
        }
        System.out.println();
    }
    public void printLockerStatus(LockerCell cell) {
        int[] stats = getOccupationStats();

        System.out.printf("\n====== 外卖柜 %s (%s) ======\n", lockerId, address);
        System.out.println("□-空  ■-占用  ★-已分配");
        System.out.println("行号");

        // 打印列号
        System.out.print("   ");
        for (int j = 1; j <= cols; j++) {
            System.out.printf("%02d ", j);
        }
        System.out.println();

        // 打印每一行
        for (int i = 0; i < rows; i++) {
            System.out.printf("%02d: ", i + 1);
            for (int j = 0; j < cols; j++) {
                if (cells[i][j] == cell) {
                    System.out.print("★  ");
                }
                else {
                    System.out.print(cells[i][j].getStatusSymbol() + "  ");
                }
            }
            System.out.println();
        }

        System.out.printf("\n统计：总%d格 | 空%d格 | 占%d格",
                stats[0], stats[0] - stats[1], stats[1]);
        if (stats[2] > 0) {
            System.out.printf(" | 过期%d格", stats[2]);
        }
        System.out.println();
    }

    // 显示占用餐格的详细信息
    public void printOccupiedCellsInfo() {
        System.out.printf("\n--- %s (%s) 占用餐格详情 ---\n", lockerId, address);

        boolean hasOccupied = false;
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                if (cells[i][j].isOccupied()) {
                    hasOccupied = true;
                    cells[i][j].printInfo();
                }
            }
        }

        if (!hasOccupied) {
            System.out.println("暂无占用餐格");
        }
    }

    // 简单状态显示
    public void printSimpleStatus() {
        int[] stats = getOccupationStats();
        System.out.printf("%s (%s): %d/%d 格可用",
                lockerId, address, stats[0] - stats[1], stats[0]);
        if (stats[2] > 0) {
            System.out.print(" 【有过期】");
        }
        System.out.println();
    }
}
class LockerList implements java.io.Serializable{
    private Locker head;
    // 用于自动生成柜编号
    private int counter = 0;/* 新增一个柜，自动生成柜ID */
    public void add(String address) {
        String id = "LK" + String.format("%03d", ++counter);
        Locker locker = new Locker(id, address);
        locker.setNext(head);
        head = locker;
    }
    public Locker findByAddress(String  address) {
        for (Locker p = head; p != null; p = p.getNext()) {
            if (p.getAddress().equals(address)) {
                return p;
            }
        }
        return null;
    }
    /* 根据柜ID查找 */
    public Locker findById(String lockerId) {
        for (Locker p = head; p != null; p = p.getNext()) {
            if (p.getLockerId().equals(lockerId)) {
                return p;
            }
        }
        return null;
    }

    /* 删除指定柜（释放占用的格） */
    public boolean remove(String lockerId) {
        Locker prev = null, cur = head;
        while (cur != null && !cur.getLockerId().equals(lockerId)) {
            prev = cur; cur = cur.getNext();
        }
        if (cur == null) {
            return false;
        }
        if (prev == null) {
            head = cur.getNext();
        }
        else {
            prev.setNext(cur.getNext());
        }
        return true;
    }

    /* 遍历 */
    public void list() {
        if (head == null) {
            System.out.println("当前没有取餐柜");
            return;
        }
        for (Locker p = head; p != null; p = p.getNext()) {
            p.printSimpleStatus();
        }
    }

    /* 暴露头指针，方便界面遍历 */
    public Locker getHead() { return head; }
}
/* ========================== 持久化外挂 ========================== */
class PersistHelper {
    private static final File FILE = new File("user.dat");

    /* 一次性把整份 DAO 写盘 */
    static void save(UserDao dao) {
        try (ObjectOutputStream oos =
                     new ObjectOutputStream(new FileOutputStream(FILE))) {
            oos.writeObject(dao);
        } catch (Exception e) {
            System.out.println("❌ 存档失败：" + e.getMessage());
        }
    }

    /* 启动时读盘；如果文件不存在则返回一个新的空 DAO */
    static UserDao load() {
        if (!FILE.exists()) return new UserDao();
        try (ObjectInputStream ois =
                     new ObjectInputStream(new FileInputStream(FILE))) {
            return (UserDao) ois.readObject();
        } catch (Exception e) {
            System.out.println("⚠️ 读档失败，重新初始化：" + e.getMessage());
            return new UserDao();
        }
    }
}


/* ========================== DAO ========================== */
class UserDao implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final CustomerList    customers    = new CustomerList();
    private final MerchantList    merchants    = new MerchantList();
    private final DeliveryManList deliveryMen  = new DeliveryManList();
    private final AdminList       admins       = new AdminList();
    private final LockerList      lockerList   = new LockerList();
    private final OrderF orderF = new OrderF();
    public UserDao() {
        admins.add(new Admin("赵六管理员", "000", "000"));
    }

    /* 以下仅用户相关 */
    public User login(int identity, String phone, String pwd) {
        switch (identity) {
            case 1: { Customer c = customers.findByPhone(phone);
                return (c != null && c.getPassword().equals(pwd)) ? c : null; }
            case 2: { DeliveryMan d = deliveryMen.findByPhone(phone);
                return (d != null && d.getPassword().equals(pwd)) ? d : null; }
            case 3: { Merchant m = merchants.findByPhone(phone);
                return (m != null && m.getPassword().equals(pwd)) ? m : null; }
            case 4: { Admin a = admins.findByPhone(phone);
                return (a != null && a.getPassword().equals(pwd)) ? a : null; }
            default: return null;
        }
    }

/**
 * 用户注册方法
 * @param identity 用户身份标识（1-顾客，2-配送员，3-商家，4-管理员）
 * @param phone 手机号码
 * @param name 用户名
 * @param pwd 密码
 * @return 注册成功返回true，失败返回false
 */
    public User register(int identity, String phone, String name, String pwd, String address) {
    // 检查手机号是否已存在
        if (phoneExists(identity, phone)) {
            return null;
        }
    // 根据不同身份类型创建对应的用户对象
        switch (identity) {
            case 1: {
                Customer newCustomer=new Customer(name,phone,pwd,"宿舍楼1栋");
                customers.add(newCustomer);
                return newCustomer;
            }
            case 2: {
                DeliveryMan newDeliveryMan=new DeliveryMan(name,phone,pwd);
                deliveryMen.add(newDeliveryMan);
                return newDeliveryMan;
            }
            case 3: {
                Merchant newMerchant=new Merchant(name,phone,pwd,address);
                merchants.add(newMerchant);
                return newMerchant;
            }
            default: return null;
        }
    }
    public void removeUser(int identity, String phone){
        switch (identity) {
            case 1 -> {
                if (customers.remove(phone)) {
                    System.out.println("删除成功");
                } else {
                    System.out.println("删除失败");
                }
            }
            case 2 -> {
                if (deliveryMen.remove(phone)) {
                    System.out.println("删除成功");
                } else {
                    System.out.println("删除失败");
                }
            }
            case 3 -> {
                if (merchants.remove(phone)) {
                    System.out.println("删除成功");
                } else {
                    System.out.println("删除失败");
                }
            }
            case 4 -> {
                if (admins.remove(phone)) {
                    System.out.println("删除成功");
                } else
                    System.out.println("删除失败");
            }
        }
    }

    public boolean phoneExists(int identity, String phone) {
        return switch (identity) {
            case 1 -> customers.phoneExists(phone);
            case 2 -> deliveryMen.phoneExists(phone);
            case 3 -> merchants.phoneExists(phone);
            case 4 -> admins.phoneExists(phone);
            default -> false;
        };
    }


    public CustomerList getCustomerList() { return customers; }
    public MerchantList getMerchantList() { return merchants; }
    public DeliveryManList getDeliveryManList() { return deliveryMen; }
    public AdminList getAdminList() { return admins; }
    public LockerList getLockerList() { return lockerList; }
    public OrderF  getOrderF() { return orderF; }
}

/* ========================== Service ========================== */
class UserService implements java.io.Serializable{
//    {
//        String[] builtIn = {
//                "宿舍楼1栋", "宿舍楼2栋", "宿舍楼3栋", "宿舍楼4栋", "宿舍楼5栋",
//                "宿舍楼6栋", "宿舍楼7栋", "宿舍楼8栋", "宿舍楼9栋", "宿舍楼10栋",
//                "宿舍楼11栋", "宿舍楼12栋", "宿舍楼13栋", "宿舍楼14栋", "宿舍楼15栋", "宿舍楼16栋",
//                "教工宿舍楼", "留学生宿舍楼",
//                "惟义楼", "先骕楼", "名达楼", "方荫楼", "实验大楼",
//                "洁琼楼", "超星楼", "天演楼", "知行楼",
//                "红色文化馆", "白鹿会馆",
//                "图书馆", "校医院"
//        };
//        for (String addr : builtIn) {
//            addLocker(addr);
//        }
//    }

    private static final long serialVersionUID = 1L;
    private static UserDao dao = new UserDao();
    public UserService() {
        this.dao = PersistHelper.load();
    }

    /* 统一写盘入口 */
    public void flush() {
        PersistHelper.save(dao);
    }
    public boolean addLocker(String address) {
        dao.getLockerList().add(address);
        flush();
        return true;
    }
    public boolean removeLocker(String lockerId) {
        boolean ok = dao.getLockerList().remove(lockerId);
        if (ok) flush();
        return ok;
    }

    public int clearExpiredCells(Locker locker) {
        int n = (locker == null) ? 0 : locker.clearExpiredCells();
        if (n > 0) flush();
        return n;
    }
    public User login(int identity, String phone, String pwd) { return dao.login(identity, phone, pwd); }
    public boolean register(int identity, String phone, String name, String pwd, String address) {
        User u=dao.register(identity, phone, name, pwd,address);
        if(u==null){
            return false;
        }
        if(u instanceof Customer){
            Customer c=(Customer)u;
            u.setUserService(this);
        }
        else if(u instanceof DeliveryMan){
            DeliveryMan d=(DeliveryMan)u;
            u.setUserService(this);
        }
        else if(u instanceof Merchant){
            Merchant m=(Merchant)u;
            u.setUserService(this);
        }
        flush();
        return true;
    }
    public void removeUser(int identity, String phone){
        dao.removeUser(identity, phone);
        flush();
    }
    public boolean phoneExists(int identity, String phone) {
        Boolean b = dao.phoneExists(identity, phone);
        flush();
        return b;
    }

    /* 订单接口直接转调 OrderF */
    public Boolean listOrder() {  return OrderF.listOrder(); }
    public Boolean listOrder(Boolean i) {  return OrderF.listOrder(i); }
    public Order removeOrder(String orderId) {
        Order o = OrderF.removeOrder(orderId);
        if (o != null) {
            flush();
        }
        return o;
    }
    public Order createOrder(Merchant m, String customerPhone) {
        Order o = OrderF.createOrder(m, dao.getCustomerList().findByPhone(customerPhone), dao.getCustomerList());
        if (o != null) {
            flush();
        }
        return o;
    }
    public Order findOrder(String orderId) { return OrderF.findOrder(orderId); }
    public boolean receiveOrder(DeliveryMan deliveryMan, String orderId) {
        boolean ok = OrderF.receiveOrder(deliveryMan, orderId);
        if (ok) {
            flush();
        }
        return ok;
    }
    public static void cleanScreen() {
        try{
            new ProcessBuilder("cmd", "/c", "cls").inheritIO().start().waitFor();
        }catch (Exception e){}
    }
    public UserDao getDao() { return dao; }
}
/* ========================== Main ========================== */
public class Main {
    private static final Scanner SC = new Scanner(System.in);
    public static final UserService US = new UserService();

    public static void main(String[] args) {
        int choice;
        do {
            US.cleanScreen();
            System.out.println("\n====== 外卖存取系统 ======");
            System.out.println(" [1] 顾客登录 \n [2] 配送员登录 \n [3] 商家登录 \n [4] 管理员登录 \n [5] 注册 \n [0] 退出");
            choice = readInt("请选择：");
            if (choice >= 1 && choice <= 4) {
                User u = login(choice);
                if (u == null) {
                    System.out.println("登录失败！");
                    pause();
                } else {
                    u.setUserService(US);
                    u.runLoop(SC);
                }
            } else if (choice == 5) {
                registerInterface();
            }
        } while (choice != 0);
        US.cleanScreen();
        US.flush();

        System.out.println("感谢使用外卖存取系统！");
    }

    /* 把登录/注册等小工具也收拢进来，保持 Main 简洁 */
    private static User login(int identity) {
        String phone = readLine("手机号：");
        String pwd = readLine("密码：");
        return US.login(identity, phone, pwd);
    }
    private static void registerInterface() {
        US.cleanScreen();
        System.out.println("\n------ 注册 ------");
        System.out.println(" [1] 顾客 \n [2] 配送员 \n [3] 商家  \n [0] 返回");
        int role = readInt("请选择：");
        if (role == 0) return;
        String phone;
        while (true) {
            phone = readLine("手机号：");
            if (phone.isBlank()) { System.out.println("手机号不能为空！"); continue; }
            if (US.phoneExists(role, phone)) { System.out.println("手机号已存在！"); continue; }
            break;
        }
        String name = readLine("姓名：");
        String pwd  = readLine("密码：");
        boolean ok =false;
        if(role==3){
            String address = readLine("店铺地址：");
            ok = US.register(role, phone, name, pwd, address);
        }
        else{
            ok = US.register(role, phone, name, pwd, "");
        }
        System.out.println(ok ? "注册成功！" : "注册失败！");
        pause();
    }

    /* 以下三个小工具供 Main 自己使用 */
    private static int readInt(String tip) {
        System.out.print(tip);
        while (!SC.hasNextInt()) {
            System.out.print("请输入数字：");
            SC.next();
        }
        int v = SC.nextInt(); SC.nextLine(); return v;
    }
    private static String readLine(String tip) { System.out.print(tip); return SC.nextLine(); }
    private static void pause() { System.out.print("\n按 Enter 返回..."); SC.nextLine(); }
}