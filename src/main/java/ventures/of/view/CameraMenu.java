package ventures.of.view;

import com.pi4j.io.gpio.PinState;
import lombok.Data;
import lombok.NoArgsConstructor;
import ventures.of.controller.CameraController;
import ventures.of.controller.MasterController;
import ventures.of.model.ValueWithIndex;
import ventures.of.util.*;
import ventures.of.view.menu.item.DirectMenuItem;
import ventures.of.view.menu.item.MenuItemInterface;
import ventures.of.view.menu.item.MenuItemSetting;
import ventures.of.view.menu.item.SuperMenuItem;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;

import static ventures.of.util.StringUtil.printVerbose;

@Data
@NoArgsConstructor
public class CameraMenu {
    private final Boolean touchEnabled = EnvironmentVariableUtil.getPropertyBool("camera.hardware.display.touch");

    private MasterController masterController;
    private Color invisibleColor = new Color(0, 0, 0, 0);
    private boolean menuShown = true;
    private int currentItem = 0;

    // Track if we're inside a SuperMenuItem
    private boolean inSuperMenu = false;
    private SuperMenuItem currentSuperMenu = null;
    private int currentSubItem = 0;

    // Menu items
    private DirectMenuItem rebootItem = new DirectMenuItem("Reboot", (e -> ProcessUtil.rebootAction()));
    private DirectMenuItem shutdownItem = new DirectMenuItem("Shutdown", (e -> ProcessUtil.shutdownAction()));
    private DirectMenuItem killCamItem = new DirectMenuItem("Kill cam", (e -> CameraController.killLibCamera()));

    private DirectMenuItem toggleMenuItem = new DirectMenuItem("Menu", (e -> toggleMenuAction()));
    private DirectMenuItem maximizeItem = new DirectMenuItem("Maximize", (e -> RobotUtil.maximizeWindow(0)));
    private DirectMenuItem showLastImage = new DirectMenuItem("Last image", (e -> showImageZoomAction(3, 3, 1, 1, "latest.jpg")), (f -> ImageViewerView.destroyFrames()));

    private DirectMenuItem shutterItem;
    private DirectMenuItem gainItem;
    private DirectMenuItem contrastItem;
    private DirectMenuItem timeBetweenItem;
    private DirectMenuItem restoreDefaultsItem;

    // Touch controls
    private DirectMenuItem startVideo = new DirectMenuItem("Start video", (e -> masterController.cameraController.triggerVideo()));
    private DirectMenuItem startTimelapse = new DirectMenuItem("Start timelapse", (e -> masterController.cameraController.triggerTimelapse()));
    private DirectMenuItem startSnapshot = new DirectMenuItem("Start snapshot", (e -> masterController.cameraController.triggerTakeStill()));

    // Main menu items
    private MenuItemInterface[] settings;
    private Font labelFont;
    private SelectedLabel selectedLabel;
    private BatteryLabel infoLabel;
    private CameraMenuFrame window;

    // Super menus
    private SuperMenuItem photoSuperMenu;
    private SuperMenuItem systemSuperMenu;

    public CameraMenu(MasterController masterController) {
        this.masterController = masterController;

        ValueWithIndex shutterTime = masterController.cameraController.getCs().getShutterTime();
        ValueWithIndex gain = masterController.cameraController.getCs().getGain();
        ValueWithIndex timeBetween = masterController.cameraController.getCs().getTlTimeBetween();
        ValueWithIndex contrast = masterController.cameraController.getCs().getContrast();

        shutterItem = new MenuItemSetting("Shutter", shutterTime);
        gainItem = new MenuItemSetting("Gain", gain, "db");
        contrastItem = new MenuItemSetting("Contrast", contrast, "");
        timeBetweenItem = new MenuItemSetting("TL time", timeBetween);
        restoreDefaultsItem = new DirectMenuItem("Restore defaults", (e -> {
            Arrays.stream(masterController.cameraController.getCs().getSettings()).forEach(ValueWithIndex::restoreDefault);
            return null;
        }));

        // Create super menu items
        photoSuperMenu = new SuperMenuItem("PHOTO >", shutterItem, gainItem, contrastItem, timeBetweenItem, restoreDefaultsItem);
        systemSuperMenu = new SuperMenuItem("SYSTEM >", rebootItem, shutdownItem, killCamItem);

        if(touchEnabled) {
            settings = new MenuItemInterface[]{toggleMenuItem, systemSuperMenu, maximizeItem,
                    showLastImage, photoSuperMenu, startVideo, startTimelapse, startSnapshot};
        } else {
            settings = new MenuItemInterface[]{toggleMenuItem, systemSuperMenu, maximizeItem,
                    showLastImage, photoSuperMenu};
        }

        labelFont = new Font(new JLabel().getFont().getName(), Font.BOLD, 20);
        selectedLabel = new SelectedLabel(getCurrentDisplayName(), labelFont);
        infoLabel = new BatteryLabel(masterController.batteryController.buildInfoText(), labelFont);
        window = new CameraMenuFrame(selectedLabel, infoLabel);
        selectedLabel.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                menuTriggerCurrentAction();
            }
        });
    }

    private Void toggleMenuAction() {
        menuShown = !menuShown;
        window.setVisible(menuShown);
        return null;
    }

    public static Void updateSettingAction(ValueWithIndex setting) {
        CameraController.killLibCamera();
        setting.incrementIndexBy(1);
        return null;
    }

    public static String buildSettingText(String settingName, ValueWithIndex setting) {
        return settingName + " (" + StringUtil.formatIntoShorterString((long) setting.getActualValue(), NumberNotations.MS_TIME_NOTATION_SUFFIXES.getMap()) + ")";
    }

    public static String buildSettingTextStaticSuffix(String settingName, ValueWithIndex setting, String notation) {
        return settingName + " (" + setting.getActualValue() + notation + ")";
    }

    public Void menuTriggerCurrentAction() {
        if (menuShown) {
            if (inSuperMenu) {
                // We're inside a super menu, trigger the sub-item action
                DirectMenuItem currentSubMenuItem = currentSuperMenu.getSettings()[currentSubItem];
                FunctionUtil.applyIfExists(currentSubMenuItem.getActionClick(), null);
            } else {
                // We're in the main menu
                MenuItemInterface currentMainItem = getCurrentMainItem();
                if (currentMainItem instanceof SuperMenuItem) {
                    // Enter the super menu
                    enterSuperMenu((SuperMenuItem) currentMainItem);
                } else if (currentMainItem instanceof DirectMenuItem) {
                    // Trigger direct menu item action
                    FunctionUtil.applyIfExists(((DirectMenuItem) currentMainItem).getActionClick(), null);
                }
            }
        } else {
            toggleMenuAction();
        }

        selectedLabel.setText(getCurrentDisplayName());
        window.pack();
        window.repaint();
        return null;
    }

    public Void menuMoveAction(int indexChange) {
        if (masterController.displayController.getClick().getState() != PinState.HIGH) {
            return null;
        }

        if (menuShown) {
            if (inSuperMenu) {
                // Navigate within the super menu
                FunctionUtil.applyIfExists(currentSuperMenu.getSettings()[currentSubItem].getChangeFromInMenu(), null);
                currentSubItem = MathUtil.incrementByAndReturnAround(currentSubItem + indexChange, 0, currentSuperMenu.getSettings().length - 1);
            } else {
                // Navigate in main menu
                FunctionUtil.applyIfExists(getCurrentMainItem().getChangeFromInMenu(), null);
                currentItem = MathUtil.incrementByAndReturnAround(currentItem + indexChange, 0, settings.length - 1);
            }

            selectedLabel.setText(getCurrentDisplayName());
            window.pack();
            window.repaint();
            printVerbose("Current item: " + getCurrentDisplayName(), false);
        }
        return null;
    }

    // Add a way to exit from super menu (e.g., long press on left button or dedicated back action)
    public Void exitSuperMenu() {
        if (inSuperMenu) {
            inSuperMenu = false;
            currentSuperMenu = null;
            currentSubItem = 0;
            selectedLabel.setText(getCurrentDisplayName());
            window.pack();
            window.repaint();
        }
        return null;
    }

    private void enterSuperMenu(SuperMenuItem superMenu) {
        inSuperMenu = true;
        currentSuperMenu = superMenu;
        currentSubItem = 0;
    }

    private String getCurrentDisplayName() {
        if (inSuperMenu) {
            // Show super menu name and current sub-item
            DirectMenuItem subItem = currentSuperMenu.getSettings()[currentSubItem];
            return currentSuperMenu.getName().apply(null).replace(" >", "") + " / " + subItem.getName().apply(null);
        } else {
            return getCurrentMainItem().getName().apply(null);
        }
    }

    public MenuItemInterface getCurrentMainItem() {
        return settings[currentItem];
    }

    private Void showImageZoomAction(int dividerX, int dividerY, int x, int y, String imageName) {
        ImageViewerView.createView(dividerX, dividerY, x, y, imageName);
        return null;
    }
}