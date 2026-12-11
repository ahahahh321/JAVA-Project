import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

public class Main extends JFrame {
    private static final String TITLE = "냉장고 관리기";
    private static final Color MUTED = new Color(91, 105, 107);
    private static final Color MOVE_OUTLINE = new Color(66, 113, 88);
    private static final Color ROOM = new Color(245, 242, 235);
    private static final Color INK = new Color(43, 53, 56);
    private static final Color STEEL_LIGHT = new Color(244, 244, 240);
    private static final Color STEEL_DARK = new Color(184, 191, 192);

    private enum ExpiryColor {
        FRESH(new Color(220, 243, 224), new Color(35, 94, 59)),
        SOON(new Color(255, 244, 189), new Color(108, 68, 12)),
        DUE(new Color(255, 216, 216), new Color(145, 37, 46));

        final Color background;
        final Color foreground;

        ExpiryColor(Color background, Color foreground) {
            this.background = background;
            this.foreground = foreground;
        }

        static ExpiryColor of(FoodItem food, LocalDate today) {
            if (food.getDaysUntilExpiry(today) <= 0) {
                return DUE;
            }
            return food.isDueSoon(today) ? SOON : FRESH;
        }
    }

    private final StorageRepository repository;
    private FridgeManager manager;
    private LocalDate today = LocalDate.now();

    private FridgeManager.Zone selectedZone = FridgeManager.Zone.FREEZER;
    private int selectedRow;
    private int selectedCol;

    private final HashMap<FridgeManager.Zone, SlotButton[][]> buttons = new HashMap<>();
    private final JDialog managementDialog;

    private final DefaultListModel<FoodItem> expiryModel = new DefaultListModel<>();
    private final JList<FoodItem> expiryList = new JList<>(expiryModel);
    private final DefaultListModel<FoodItem> expiredModel = new DefaultListModel<>();
    private final JList<FoodItem> expiredList = new JList<>(expiredModel);

    private FoodItem moveSource;

    private final JLabel position = new JLabel();
    private final JLabel notice = new JLabel(" ");
    private final DefaultListModel<String> slotFoodModel = new DefaultListModel<>();
    private final JList<String> slotFoodList = new JList<>(slotFoodModel);
    private boolean refreshingSlotFoods;

    private final JTextField name = new JTextField();
    private final JComboBox<FoodItem.Category> category = new JComboBox<>(FoodItem.Category.values());
    private final JTextField quantity = new JTextField();

    private final JTextField expiryYear = new JTextField(4);
    private final JTextField expiryMonth = dateField(2);
    private final JTextField expiryDay = dateField(2);

    public Main(StorageRepository repository) {
        super(TITLE);
        this.repository = repository;
        String loadError = loadData();
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(535, 570));
        setSize(820, 760);
        setLocationRelativeTo(null);

        managementDialog = new JDialog(this, "칸 관리", false);
        managementDialog.setDefaultCloseOperation(JDialog.HIDE_ON_CLOSE);
        managementDialog.setContentPane(createManagementPanel());
        managementDialog.setSize(560, 420);
        setContentPane(createFridge());
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "cancelMove");
        getRootPane().getActionMap().put("cancelMove", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (moveSource != null) {
                    clearMove();
                    refreshGrid();
                }
            }
        });

        refreshSlotFoods(0);
        refreshViews();
        if (loadError != null) {
            SwingUtilities.invokeLater(() -> showError(loadError));
        }
    }

    // 시작 시 저장 파일 읽기, 실패 시 빈 상태로 실행하고 오류 안내
    private String loadData() {
        try {
            manager = new FridgeManager(repository.loadFoods());
            return null;
        } catch (IOException e) {
            manager = new FridgeManager(List.of());
            return "식재료 파일을 읽지 못했습니다. " + e.getMessage();
        }
    }


    private void showDialog(JDialog dialog) {
        if (!dialog.isVisible()) {
            Rectangle screen = getGraphicsConfiguration().getBounds();
            int right = getX() + getWidth() + 12;
            if (right + dialog.getWidth() <= screen.x + screen.width) {
                dialog.setLocation(right, getY());
            } else {
                dialog.setLocationRelativeTo(this);
            }
        }
        dialog.setVisible(true);
        dialog.toFront();
    }

    private JPanel createFridge() {
        JPanel fridge = spacedPanel();
        fridge.setBackground(ROOM);
        fridge.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel appliance = new JPanel(new GridBagLayout());
        appliance.setOpaque(false);
        GridBagConstraints cell = new GridBagConstraints();
        cell.gridx = 0;
        cell.gridy = 0;
        cell.weightx = 0.73;
        cell.weighty = 0.36;
        cell.fill = GridBagConstraints.BOTH;
        cell.insets = new Insets(0, 0, 5, 0);
        appliance.add(cabinet(FridgeManager.Zone.FREEZER), cell);
        cell.gridy = 1;
        cell.weighty = 0.64;
        cell.insets = new Insets(0, 0, 0, 0);
        appliance.add(cabinet(FridgeManager.Zone.FRIDGE), cell);
        cell.gridx = 1;
        cell.weightx = 0.27;
        cell.insets = new Insets(4, 7, 6, 0);
        appliance.add(cabinet(FridgeManager.Zone.DOOR), cell);
        cell.gridy = 0;
        cell.weighty = 0.36;
        cell.insets = new Insets(18, 12, 13, 0);
        appliance.add(createExpiryList(), cell);
        fridge.add(appliance, BorderLayout.CENTER);
        return fridge;
    }

    private JPanel createExpiryList() {
        JPanel panel = roundedSurface(new Color(254, 253, 249), new Color(242, 240, 233),
                new Color(211, 208, 198), 18);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 9, 9, 9));
        JLabel title = new JLabel("유통기한 LIST");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        title.setForeground(INK);
        panel.add(title, BorderLayout.NORTH);
        JPanel lists = new JPanel(new GridLayout(2, 1, 0, 6));
        lists.setOpaque(false);
        lists.add(expiryScroll(expiryList, "보관 중인 식재료 없음"));
        JPanel expiredPanel = new JPanel(new BorderLayout(0, 4));
        expiredPanel.setOpaque(false);
        JLabel expiredTitle = new JLabel("유통기한 지난 식재료");
        expiredTitle.setFont(expiredTitle.getFont().deriveFont(Font.BOLD, 13f));
        expiredTitle.setForeground(ExpiryColor.DUE.foreground);
        expiredPanel.add(expiredTitle, BorderLayout.NORTH);
        expiredPanel.add(expiryScroll(expiredList, "지난 식재료 없음"), BorderLayout.CENTER);
        lists.add(expiredPanel);
        panel.add(lists, BorderLayout.CENTER);
        JLabel hint = new JLabel("<html>식재료를 Ctrl + 클릭 하면 이동시킬 수 있습니다.</html>");
        hint.setForeground(MUTED);
        panel.add(hint, BorderLayout.SOUTH);
        return panel;
    }

    private JScrollPane expiryScroll(JList<FoodItem> list, String emptyText) {
        list.setBackground(new Color(252, 251, 246));
        list.setFixedCellHeight(43);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer((source, food, index, selected, focus) -> expiryRow(food, selected, emptyText));
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                int index = list.locationToIndex(event.getPoint());
                if (event.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(event)
                        && index >= 0 && list.getCellBounds(index, index).contains(event.getPoint())) {
                    FoodItem food = list.getModel().getElementAt(index);
                    if (food != null && moveSource == null) {
                        FridgeManager.Zone zone = food.getZone();
                        int item = manager.getItems(zone, food.getRow(), food.getCol()).indexOf(food);
                        selectSlot(zone, food.getRow(), food.getCol(), item);
                        notice.setText(" ");
                        showDialog(managementDialog);
                    }
                }
            }
        });
        JScrollPane scroll = new JScrollPane(list);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setPreferredSize(new Dimension(190, 70));
        return scroll;
    }

    private JPanel expiryRow(FoodItem food, boolean selected, String emptyText) {
        JPanel row = new JPanel(new BorderLayout(4, 2));
        row.setBorder(BorderFactory.createEmptyBorder(5, 4, 5, 4));
        row.setBackground(selected ? new Color(239, 235, 221) : expiryList.getBackground());
        if (food == null) {
            row.add(new JLabel(emptyText), BorderLayout.CENTER);
            return row;
        }
        JLabel nameLabel = new JLabel(food.getName() + " " + food.getQuantity() + "개");
        nameLabel.setForeground(INK);
        nameLabel.setFont(nameLabel.getFont().deriveFont(Font.BOLD, 13f));
        row.add(nameLabel, BorderLayout.CENTER);
        FridgeManager.Zone zone = food.getZone();
        JLabel dateLabel = new JLabel(food.getExpiryDate() + " · "
                + FridgeManager.positionOf(zone, food.getRow(), food.getCol()));
        dateLabel.setForeground(MUTED);
        dateLabel.setFont(dateLabel.getFont().deriveFont(Font.PLAIN, 11f));
        row.add(dateLabel, BorderLayout.SOUTH);
        JLabel badge = new JLabel(food.getDDay(today));
        badge.setOpaque(true);
        badge.setBorder(BorderFactory.createEmptyBorder(2, 5, 2, 5));
        ExpiryColor colors = ExpiryColor.of(food, today);
        badge.setBackground(colors.background);
        badge.setForeground(colors.foreground);
        JPanel badgeHolder = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
        badgeHolder.setOpaque(false);
        badgeHolder.add(badge);
        row.add(badgeHolder, BorderLayout.EAST);
        return row;
    }

    private JPanel cabinet(FridgeManager.Zone zone) {
        JPanel cabinet = roundedSurface(STEEL_LIGHT, STEEL_DARK, new Color(137, 148, 149), 24);
        cabinet.setBorder(BorderFactory.createEmptyBorder(9, 9, 9, 9));
        JPanel liner = roundedSurface(new Color(253, 255, 254), new Color(223, 232, 231), new Color(150, 162, 163), 17);
        liner.setBorder(BorderFactory.createEmptyBorder(8, 9, 9, 9));
        JLabel label = new JLabel(zone.getLabel());
        label.setForeground(INK);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 16f));
        liner.add(label, BorderLayout.NORTH);
        liner.add(createZone(zone), BorderLayout.CENTER);
        cabinet.add(liner, BorderLayout.CENTER);
        if (zone != FridgeManager.Zone.DOOR) {
            JPanel handle = new JPanel(new GridBagLayout());
            handle.setOpaque(false);
            JPanel grip = roundedSurface(new Color(145, 156, 157), new Color(77, 89, 92), new Color(90, 101, 103), 8);
            grip.setPreferredSize(new Dimension(9, zone == FridgeManager.Zone.FREEZER ? 44 : 68));
            handle.add(grip);
            cabinet.add(handle, BorderLayout.EAST);
        }
        return cabinet;
    }

    private JPanel createZone(FridgeManager.Zone zone) {
        SlotButton[][] grid = new SlotButton[zone.getRows()][zone.getCols()];
        JPanel panel = new JPanel(new GridLayout(zone.getRows(), zone.getCols(), 7, 8));
        panel.setOpaque(false);
        for (int row = 0; row < zone.getRows(); row++) {
            for (int col = 0; col < zone.getCols(); col++) {
                int slotRow = row;
                int slotCol = col;
                SlotButton button = new SlotButton(zone, slotRow, slotCol);
                button.setFont(button.getFont().deriveFont(Font.PLAIN, 13f));
                // 키보드로 칸을 선택하는 경우의 처리, 마우스는 클릭한 식재료 줄을 별도로 확인
                button.addActionListener(event -> {
                    if (!(EventQueue.getCurrentEvent() instanceof MouseEvent)) {
                        clickSlot(zone, slotRow, slotCol, false, button.firstVisible);
                    }
                });
                MouseAdapter rowMouse = new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent event) {
                        if (!SwingUtilities.isLeftMouseButton(event) || event.getClickCount() != 1) {
                            return;
                        }
                        if (moveSource == null && button.isPageRow(event.getY())) {
                            button.nextRows();
                            return;
                        }
                        clickSlot(zone, slotRow, slotCol, event.isControlDown(), button.foodIndexAt(event.getY()));
                    }

                    @Override
                    public void mouseMoved(MouseEvent event) {
                        button.highlightRow(event.getY());
                    }

                    @Override
                    public void mouseExited(MouseEvent event) {
                        button.highlightRow(-1);
                    }
                };
                button.addMouseListener(rowMouse);
                button.addMouseMotionListener(rowMouse);
                button.addMouseWheelListener(event -> button.scrollRows(event.getWheelRotation()));
                grid[row][col] = button;
                JPanel shelf = new JPanel(new BorderLayout());
                shelf.setBackground(new Color(235, 242, 241));
                shelf.setBorder(BorderFactory.createMatteBorder(0, 0, zone == FridgeManager.Zone.DOOR ? 7 : 4, 0,
                        new Color(169, 187, 184)));
                shelf.add(button, BorderLayout.CENTER);
                panel.add(shelf);
            }
        }
        buttons.put(zone, grid);
        return panel;
    }

    private static JPanel roundedSurface(Color top, Color bottom, Color edge, int radius) {
        JPanel panel = new JPanel(new BorderLayout(7, 7)) {
            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D copy = (Graphics2D) graphics.create();
                copy.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                copy.setPaint(new GradientPaint(0, 0, top, getWidth(), Math.max(1, getHeight()), bottom));
                copy.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
                copy.setColor(edge);
                copy.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
                copy.dispose();
            }
        };
        panel.setOpaque(false);
        return panel;
    }

    private JPanel createManagementPanel() {
        JPanel tab = spacedPanel();
        tab.setBorder(BorderFactory.createEmptyBorder(12, 10, 10, 10));
        position.setFont(position.getFont().deriveFont(Font.BOLD, 16f));
        JPanel heading = spacedPanel();
        heading.add(position, BorderLayout.WEST);
        heading.add(actionButton("식재료 추가", () -> {
            slotFoodList.clearSelection();
            fillForm();
            notice.setText("새 식재료");
            name.requestFocusInWindow();
        }), BorderLayout.EAST);
        tab.add(heading, BorderLayout.NORTH);
        JPanel form = new JPanel(new GridBagLayout());
        addField(form, 0, "식재료명", name);
        addField(form, 1, "식재료 분류", category);
        addField(form, 2, "수량", quantity);
        JPanel dateParts = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
        expiryYear.setHorizontalAlignment(JTextField.CENTER);
        dateParts.add(expiryYear);
        dateParts.add(new JLabel("년"));
        dateParts.add(expiryMonth);
        dateParts.add(new JLabel("월"));
        dateParts.add(expiryDay);
        dateParts.add(new JLabel("일"));
        addField(form, 3, "유통기한", dateParts);
        JPanel formHolder = spacedPanel();
        slotFoodList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        slotFoodList.addListSelectionListener(event -> {
            if (!refreshingSlotFoods && !event.getValueIsAdjusting()) {
                fillForm();
            }
        });
        formHolder.add(titledScroll("식재료", slotFoodList), BorderLayout.CENTER);
        formHolder.add(form, BorderLayout.SOUTH);
        tab.add(formHolder, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
        actions.add(actionButton("삭제", this::emptyFood));
        actions.add(actionButton("저장", this::registerFood));
        JPanel footer = spacedPanel();
        notice.setForeground(MUTED);
        footer.add(notice, BorderLayout.CENTER);
        footer.add(actions, BorderLayout.EAST);
        tab.add(footer, BorderLayout.SOUTH);
        return tab;
    }

    // Ctrl+클릭으로 출발 식재료를 고른 뒤 다음 클릭으로 이동
    private void clickSlot(FridgeManager.Zone zone, int row, int col, boolean control, int itemIndex) {
        if (moveSource != null) {
            FridgeManager.Zone from = moveSource.getZone();
            int fromRow = moveSource.getRow();
            int fromCol = moveSource.getCol();
            // 출발 칸을 다시 클릭한 경우 이동 취소
            if (zone == from && row == fromRow && col == fromCol) {
                clearMove();
                refreshGrid();
            } else {
                int item = manager.getItems(from, fromRow, fromCol).indexOf(moveSource);
                change(updated -> updated.moveOne(from, fromRow, fromCol, item, zone, row, col));
            }
            return;
        }
        if (control) {
            List<FoodItem> foods = manager.getItems(zone, row, col);
            if (itemIndex < 0 || itemIndex >= foods.size()) {
                showError("식재료가 든 칸에서 ctrl+클릭으로 이동을 시작해 주세요.");
                return;
            }
            moveSource = foods.get(itemIndex);
            setTitle(moveSource.getName() + " 1개 이동 · 대상 칸 선택 (Esc 취소)");
            managementDialog.setVisible(false);
            refreshGrid();
            return;
        }
        selectSlot(zone, row, col, Math.max(0, itemIndex));
        notice.setText(" ");
        showDialog(managementDialog);
    }

    private void clearMove() {
        moveSource = null;
        setTitle(TITLE);
    }

    private void registerFood() {
        int index = slotFoodList.getSelectedIndex();
        boolean editing = selectedFood() != null;
        try {
            int amount = Integer.parseInt(quantity.getText().strip());
            LocalDate date = readExpiry();
            FoodItem.Category selectedCategory = (FoodItem.Category) category.getSelectedItem();
            boolean saved;
            if (editing) {
                saved = change(updated -> updated.update(selectedZone, selectedRow, selectedCol, index,
                        name.getText(), amount, date, selectedCategory));
            } else {
                saved = change(updated -> updated.add(selectedZone, selectedRow, selectedCol,
                        name.getText(), amount, date, selectedCategory));
            }
            if (saved) {
                refreshSlotFoods(editing ? index : slotFoodModel.size());
                notice.setText(" ");
                JOptionPane.showMessageDialog(managementDialog, "식재료를 저장했습니다.", "저장 완료",
                        JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (NumberFormatException e) {
            showError("수량은 1 이상의 정수로 입력해 주세요.");
        } catch (DateTimeParseException e) {
            showError("유통기한의 년·월·일을 올바르게 입력해 주세요.");
        }
    }

    // 년·월·일 입력 형식과 실제 날짜 유효성 검사
    private LocalDate readExpiry() {
        String year = expiryYear.getText().strip();
        String month = expiryMonth.getText().strip();
        String day = expiryDay.getText().strip();
        if (!year.matches("[0-9]{4}") || !month.matches("[0-9]{1,2}") || !day.matches("[0-9]{1,2}")) {
            throw new DateTimeParseException("유통기한 입력 오류", year + "-" + month + "-" + day, 0);
        }
        return LocalDate.parse(year + "-" + (month.length() == 1 ? "0" + month : month)
                + "-" + (day.length() == 1 ? "0" + day : day));
    }

    private void fillExpiry(LocalDate date) {
        if (date == null) {
            expiryYear.setText("");
            expiryMonth.setText("");
            expiryDay.setText("");
            return;
        }
        String iso = date.toString();
        expiryYear.setText(iso.substring(0, 4));
        expiryMonth.setText(iso.substring(5, 7));
        expiryDay.setText(iso.substring(8, 10));
    }

    private void emptyFood() {
        int index = slotFoodList.getSelectedIndex();
        FoodItem food = selectedFood();
        if (food == null) {
            showError("비울 식재료를 칸 목록에서 선택해 주세요.");
            return;
        }
        int selected = JOptionPane.showConfirmDialog(messageParent(),
                food.getName() + "을(를) 삭제할까요?", "식재료 삭제", JOptionPane.YES_NO_OPTION);
        if (selected == JOptionPane.YES_OPTION
                && change(updated -> updated.remove(selectedZone, selectedRow, selectedCol, index))) {
            refreshSlotFoods(index);
            notice.setText("식재료 삭제 완료");
        }
    }

    private boolean change(Consumer<FridgeManager> action) {
        try {
            // 저장 실패 시 현재 냉장고 상태를 유지하도록 복사본에 먼저 변경 적용
            FridgeManager updated = new FridgeManager(manager.getAll());
            action.accept(updated);
            repository.save(updated.getAll());
            manager = updated;
            clearMove();
            refreshViews();
            return true;
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
        } catch (IOException e) {
            showError("변경 내용을 저장하지 못했습니다. " + e.getMessage());
        }
        return false;
    }


    private void selectSlot(FridgeManager.Zone zone, int row, int col, int itemIndex) {
        selectedZone = zone;
        selectedRow = row;
        selectedCol = col;
        refreshSlotFoods(itemIndex);
    }

    private void refreshSlotFoods(int preferredIndex) {
        refreshingSlotFoods = true;
        slotFoodModel.clear();
        for (FoodItem food : manager.getItems(selectedZone, selectedRow, selectedCol)) {
            slotFoodModel.addElement(food.getName() + " " + food.getQuantity() + "개 · " + food.getExpiryDate());
        }
        if (!slotFoodModel.isEmpty()) {
            slotFoodList.setSelectedIndex(Math.min(preferredIndex, slotFoodModel.size() - 1));
        }
        refreshingSlotFoods = false;
        fillForm();
    }

    private FoodItem selectedFood() {
        List<FoodItem> foods = manager.getItems(selectedZone, selectedRow, selectedCol);
        int index = slotFoodList.getSelectedIndex();
        return index >= 0 && index < foods.size() ? foods.get(index) : null;
    }

    private void fillForm() {
        FoodItem food = selectedFood();
        position.setText(FridgeManager.positionOf(selectedZone, selectedRow, selectedCol));
        name.setText(food == null ? "" : food.getName());
        category.setSelectedItem(food == null ? FoodItem.Category.GENERAL : food.getCategory());
        quantity.setText(food == null ? "1" : Integer.toString(food.getQuantity()));
        fillExpiry(food == null ? null : food.getExpiryDate());
    }

    // 유통기한순으로 정렬된 식재료를 보관 중과 만료 목록으로 분리
    private void refreshViews() {
        today = LocalDate.now();
        expiryModel.clear();
        expiredModel.clear();
        for (FoodItem food : manager.getByExpiry()) {
            if (food.getExpiryDate().isBefore(today)) {
                expiredModel.addElement(food);
            } else {
                expiryModel.addElement(food);
            }
        }
        if (expiryModel.isEmpty()) {
            expiryModel.addElement(null);
        }
        if (expiredModel.isEmpty()) {
            expiredModel.addElement(null);
        }
        refreshGrid();
    }

    private void refreshGrid() {
        for (FridgeManager.Zone zone : FridgeManager.Zone.values()) {
            SlotButton[][] grid = buttons.get(zone);
            for (int row = 0; row < grid.length; row++) {
                for (int col = 0; col < grid[row].length; col++) {
                    SlotButton button = grid[row][col];
                    List<FoodItem> foods = manager.getItems(zone, row, col);
                    button.updateFoods(foods, today, moveSource);
                }
            }
        }
    }

    private static class SlotButton extends JButton {
        private final String slotName;
        private List<FoodItem> foods = new ArrayList<>();
        private LocalDate today;
        private FoodItem moving;
        // 한 칸에 최대 세 줄을 표시하기 위한 첫 표시 항목의 위치
        private int firstVisible;
        private int hoverY = -1;

        SlotButton(FridgeManager.Zone zone, int row, int col) {
            slotName = FridgeManager.slotName(zone, row, col);
            setOpaque(false);
            setContentAreaFilled(false);
            setRolloverEnabled(true);
            setPreferredSize(new Dimension(118, 64));
            setBorder(BorderFactory.createLineBorder(new Color(200, 207, 216), 1, true));
        }

        void updateFoods(List<FoodItem> items, LocalDate date, FoodItem moveSource) {
            foods = items;
            today = date;
            moving = moveSource;
            firstVisible = Math.min(firstVisible, lastStart());
            repaint();
        }

        int foodIndexAt(int y) {
            for (int row = 0; row < visibleRows(); row++) {
                if (y >= rowTop(row) && y < rowTop(row + 1)) {
                    return firstVisible + row;
                }
            }
            return -1;
        }

        boolean isPageRow(int y) {
            return lastStart() > 0 && y >= rowTop(visibleRows()) && y < getHeight();
        }

        void nextRows() {
            firstVisible = firstVisible == lastStart() ? 0 : Math.min(firstVisible + visibleRows(), lastStart());
            repaint();
        }

        void scrollRows(int amount) {
            firstVisible = Math.max(0, Math.min(lastStart(), firstVisible + amount));
            repaint();
        }

        void highlightRow(int y) {
            hoverY = y;
            repaint();
        }

        private int visibleRows() {
            return Math.min(foods.size(), 3);
        }

        private int lastStart() {
            return Math.max(0, foods.size() - visibleRows());
        }

        private int rowTop(int row) {
            int pagesHeight = lastStart() > 0 ? 18 : 0;
            return 3 + row * Math.max(1, getHeight() - 6 - pagesHeight) / visibleRows();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            canvas.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            canvas.setColor(getModel().isRollover() || isFocusOwner() ? new Color(241, 244, 243)
                    : foods.isEmpty() ? new Color(246, 248, 248) : new Color(254, 255, 255));
            canvas.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 10, 10);
            if (foods.isEmpty()) {
                canvas.setFont(getFont().deriveFont(Font.BOLD, 15f));
                centerText(canvas, "빈 칸", getHeight() / 2 - 1, INK);
                canvas.setFont(getFont().deriveFont(Font.PLAIN, 12f));
                centerText(canvas, slotName, getHeight() / 2 + 17, MUTED);
            } else {
                paintItems(canvas);
            }
            canvas.dispose();
        }

        private void paintItems(Graphics2D canvas) {
            int visible = visibleRows();
            for (int i = 0; i < visible; i++) {
                int top = rowTop(i);
                int bottom = rowTop(i + 1);
                FoodItem food = foods.get(i + firstVisible);
                if (food == moving || (hoverY >= top && hoverY < bottom)) {
                    canvas.setColor(food == moving ? new Color(225, 241, 231) : new Color(239, 243, 242));
                    canvas.fillRoundRect(3, top, getWidth() - 6, bottom - top, 7, 7);
                }
                if (food == moving) {
                    canvas.setColor(MOVE_OUTLINE);
                    canvas.drawRoundRect(3, top, getWidth() - 7, bottom - top - 1, 7, 7);
                }
                paintItem(canvas, food, top, bottom - top);
                if (i + 1 < visible || lastStart() > 0) {
                    canvas.setColor(new Color(215, 224, 222));
                    canvas.drawLine(4, bottom, getWidth() - 5, bottom);
                }
            }
            if (lastStart() > 0) {
                canvas.setFont(getFont().deriveFont(Font.PLAIN, 11f));
                canvas.setColor(MUTED);
                int start = rowTop(visible);
                int baseline = centeredBaseline(canvas, start, getHeight() - start - 2);
                canvas.drawString((firstVisible + 1) + "–" + (firstVisible + visible) + " / "
                        + foods.size() + " 항목  ↕", 8, baseline);
            }
        }

        private void paintItem(Graphics2D canvas, FoodItem food, int top, int height) {
            String status = food.getDDay(today);
            ExpiryColor colors = ExpiryColor.of(food, today);
            canvas.setFont(getFont().deriveFont(Font.BOLD, 12f));
            int statusWidth = canvas.getFontMetrics().stringWidth(status) + 12;
            int statusX = getWidth() - statusWidth - 7;
            int pillHeight = Math.min(19, Math.max(10, height - 2));
            canvas.setColor(colors.background);
            canvas.fillRoundRect(statusX, top + (height - pillHeight) / 2, statusWidth, pillHeight, 10, 10);
            canvas.setColor(colors.foreground);
            canvas.drawString(status, statusX + 6, centeredBaseline(canvas, top, height));

            canvas.setFont(getFont().deriveFont(Font.PLAIN, 12f));
            String quantity = food.getQuantity() + "개";
            int quantityWidth = canvas.getFontMetrics().stringWidth(quantity);
            int quantityX = statusX - quantityWidth - 5;
            canvas.setColor(MUTED);
            canvas.drawString(quantity, quantityX, centeredBaseline(canvas, top, height));
            canvas.setFont(getFont().deriveFont(Font.BOLD, 15f));
            canvas.setColor(INK);
            canvas.drawString(fit(food.getName(), canvas.getFontMetrics(), quantityX - 13),
                    8, centeredBaseline(canvas, top, height));
        }

        private void centerText(Graphics2D canvas, String text, int baseline, Color color) {
            canvas.setColor(color);
            canvas.drawString(text, (getWidth() - canvas.getFontMetrics().stringWidth(text)) / 2, baseline);
        }

        private int centeredBaseline(Graphics2D canvas, int top, int height) {
            FontMetrics metrics = canvas.getFontMetrics();
            return top + (height - metrics.getHeight()) / 2 + metrics.getAscent();
        }

        private String fit(String text, FontMetrics metrics, int width) {
            if (metrics.stringWidth(text) <= width) {
                return text;
            }
            if (width < metrics.stringWidth("…")) {
                return "";
            }
            int end = text.length();
            while (end > 0 && metrics.stringWidth(text.substring(0, end) + "…") > width) {
                end--;
            }
            return text.substring(0, end) + "…";
        }
    }

    private void showError(String text) {
        JOptionPane.showMessageDialog(messageParent(), text, "오류", JOptionPane.ERROR_MESSAGE);
    }

    private Window messageParent() {
        Window active = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
        if (active == managementDialog) {
            return active;
        }
        return this;
    }

    private static JPanel spacedPanel() {
        return new JPanel(new BorderLayout(8, 8));
    }


    private static JScrollPane titledScroll(String title, java.awt.Component component) {
        JScrollPane scroll = new JScrollPane(component);
        scroll.setBorder(BorderFactory.createTitledBorder(title));
        return scroll;
    }

    private static JButton actionButton(String title, Runnable action) {
        JButton button = new JButton(title);
        button.addActionListener(event -> action.run());
        return button;
    }

    private static JTextField dateField(int columns) {
        JTextField field = new JTextField(columns);
        field.setHorizontalAlignment(JTextField.CENTER);
        return field;
    }

    private static void addField(JPanel form, int row, String title, java.awt.Component field) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row;
        c.gridx = 0;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(5, 0, 5, 10);
        form.add(new JLabel(title), c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(5, 0, 5, 0);
        form.add(field, c);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main(new FileStorageRepository(Path.of("."))).setVisible(true));
    }
}
