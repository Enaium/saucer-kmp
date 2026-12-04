@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package cn.enaium.saucer.examples.macosmenu

import cn.enaium.saucer.Webview
import kotlinx.cinterop.ObjCAction
import platform.AppKit.NSApplication
import platform.AppKit.NSEventModifierFlagCommand
import platform.AppKit.NSEventModifierFlagOption
import platform.AppKit.NSMenu
import platform.AppKit.NSMenuItem
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSSelectorFromString
import platform.darwin.NSObject

private class MenuActions(private val webview: Webview) : NSObject() {
    @ObjCAction
    fun reloadPage(sender: NSObject?) {
        webview.reload()
    }

    @ObjCAction
    fun toggleDevTools(sender: NSObject?) {
        webview.setDevTools(!webview.devTools)
    }
}

private var retainedActions: MenuActions? = null

private fun menuItem(title: String, action: String? = null, key: String = ""): NSMenuItem =
    NSMenuItem(
        title = title,
        action = action?.let(::NSSelectorFromString),
        keyEquivalent = key,
    )

private fun submenu(parent: NSMenu, title: String): NSMenu {
    val item = menuItem(title)
    parent.addItem(item)
    val menu = NSMenu(title = title)
    item.submenu = menu
    return menu
}

actual fun installGlobalMenu(webview: Webview): Boolean {
    val actions = MenuActions(webview)
    retainedActions = actions

    val application = NSApplication.sharedApplication()
    val appName = NSProcessInfo.processInfo.processName
    val mainMenu = NSMenu(title = "Main")

    // Application
    val appMenu = submenu(mainMenu, appName)
    appMenu.addItem(menuItem("About $appName", "orderFrontStandardAboutPanel:"))
    appMenu.addItem(NSMenuItem.separatorItem())
    appMenu.addItem(menuItem("Hide $appName", "hide:", "h"))
    val hideOthers = menuItem("Hide Others", "hideOtherApplications:", "h")
    hideOthers.keyEquivalentModifierMask = NSEventModifierFlagOption or NSEventModifierFlagCommand
    appMenu.addItem(hideOthers)
    appMenu.addItem(menuItem("Show All", "unhideAllApplications:"))
    appMenu.addItem(NSMenuItem.separatorItem())
    appMenu.addItem(menuItem("Quit $appName", "terminate:", "q"))

    // File
    val fileMenu = submenu(mainMenu, "File")
    val reload = menuItem("Reload", "reloadPage:", "r")
    reload.target = actions
    fileMenu.addItem(reload)
    fileMenu.addItem(menuItem("Close Window", "performClose:", "w"))

    // Edit
    val editMenu = submenu(mainMenu, "Edit")
    editMenu.addItem(menuItem("Undo", "undo:", "z"))
    editMenu.addItem(menuItem("Redo", "redo:", "Z"))
    editMenu.addItem(NSMenuItem.separatorItem())
    editMenu.addItem(menuItem("Cut", "cut:", "x"))
    editMenu.addItem(menuItem("Copy", "copy:", "c"))
    editMenu.addItem(menuItem("Paste", "paste:", "v"))
    editMenu.addItem(NSMenuItem.separatorItem())
    editMenu.addItem(menuItem("Select All", "selectAll:", "a"))

    // View
    val viewMenu = submenu(mainMenu, "View")
    val devTools = menuItem("Toggle Developer Tools", "toggleDevTools:", "i")
    devTools.target = actions
    devTools.keyEquivalentModifierMask = NSEventModifierFlagOption or NSEventModifierFlagCommand
    viewMenu.addItem(devTools)

    // Window
    val windowMenu = submenu(mainMenu, "Window")
    windowMenu.addItem(menuItem("Minimize", "performMiniaturize:", "m"))
    windowMenu.addItem(menuItem("Zoom", "performZoom:"))
    windowMenu.addItem(menuItem("Close", "performClose:"))

    application.mainMenu = mainMenu
    return true
}
