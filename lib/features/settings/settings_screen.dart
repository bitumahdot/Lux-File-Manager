import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/core/app_controller.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/services/native_bridge.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';
import 'package:lux_file_manager/widgets/lux_primitives.dart';

class SettingsScreen extends StatelessWidget {
  const SettingsScreen({super.key, required this.app});
  final LuxAppController app;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Scaffold(
      backgroundColor: c.canvas,
      body: SafeArea(
        child: ListenableBuilder(
          listenable: app,
          builder: (context, _) => Column(
            children: [
              LuxTopBar(title: 'Settings', onBack: () => Navigator.pop(context)),
              Expanded(
                child: ListView(
                  padding: const EdgeInsets.fromLTRB(18, 8, 18, 36),
                  children: [
                    _hdr('APPEARANCE', c),
                    LuxCard(
                      padding: const EdgeInsets.all(16),
                      child: Container(
                        padding: const EdgeInsets.all(4),
                        decoration: BoxDecoration(color: c.surfaceMuted, borderRadius: BorderRadius.circular(24)),
                        child: Row(
                          children: LuxThemeMode.values.map((m) {
                            final active = app.themeMode == m;
                            final label = m == LuxThemeMode.light ? 'Light' : m == LuxThemeMode.dark ? 'Dark' : 'System';
                            return Expanded(
                              child: GestureDetector(
                                onTap: () => app.setThemeMode(m),
                                child: AnimatedContainer(
                                  duration: const Duration(milliseconds: 160),
                                  padding: const EdgeInsets.symmetric(vertical: 9),
                                  decoration: BoxDecoration(
                                    color: active ? c.surface : Colors.transparent,
                                    borderRadius: BorderRadius.circular(20),
                                  ),
                                  alignment: Alignment.center,
                                  child: Text(label, style: TextStyle(fontWeight: FontWeight.w600, fontSize: 13.5, color: active ? c.inkPrimary : c.inkSecondary)),
                                ),
                              ),
                            );
                          }).toList(),
                        ),
                      ),
                    ),
                    const SizedBox(height: 20),

                    _hdr('DISPLAY & PERFORMANCE', c),
                    LuxCard(
                      child: Column(
                        children: [
                          SwitchListTile(title: const Text('Show hidden files'), value: app.showHidden, onChanged: (v) => app.setPref('showHidden', v)),
                          Divider(height: 1, indent: 16, endIndent: 16, color: c.hairline),
                          SwitchListTile(title: const Text('Default to Grid view'), value: app.defaultGridView, onChanged: (v) => app.setPref('gridView', v)),
                          Divider(height: 1, indent: 16, endIndent: 16, color: c.hairline),
                          SwitchListTile(title: const Text('Compact density mode'), subtitle: const Text('Tuned for budget devices'), value: app.compactMode, onChanged: (v) => app.setPref('compactMode', v)),
                          Divider(height: 1, indent: 16, endIndent: 16, color: c.hairline),
                          SwitchListTile(title: const Text('Reduce animations'), value: app.reduceMotion, onChanged: (v) => app.setPref('reduceMotion', v)),
                          Divider(height: 1, indent: 16, endIndent: 16, color: c.hairline),
                          SwitchListTile(title: const Text('Haptic feedback'), value: app.hapticsEnabled, onChanged: (v) => app.setPref('haptics', v)),
                        ],
                      ),
                    ),
                    const SizedBox(height: 20),

                    _hdr('STORAGE & PRIVACY', c),
                    LuxCard(
                      child: Column(
                        children: [
                          ListTile(
                            leading: Icon(Icons.security_outlined, color: c.accent),
                            title: const Text('All Files Access'),
                            subtitle: const Text('Manage Android storage permission'),
                            trailing: Icon(Icons.chevron_right_rounded, color: c.inkTertiary),
                            onTap: () => NativeBridge.instance.invoke('openAllFilesSettings'),
                          ),
                          Divider(height: 1, indent: 56, endIndent: 16, color: c.hairline),
                          ListTile(
                            leading: Icon(Icons.folder_open_outlined, color: c.accent),
                            title: const Text('Connect SD / USB via SAF'),
                            trailing: Icon(Icons.chevron_right_rounded, color: c.inkTertiary),
                            onTap: () => NativeBridge.instance.invoke('openSafPicker'),
                          ),
                          Divider(height: 1, indent: 56, endIndent: 16, color: c.hairline),
                          ListTile(
                            leading: Icon(Icons.lock_outline_rounded, color: c.emerald),
                            title: const Text('Privacy & Permission Audit'),
                            subtitle: const Text('No INTERNET permission declared'),
                            trailing: Icon(Icons.chevron_right_rounded, color: c.inkTertiary),
                            onTap: () => _showAudit(context),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _hdr(String t, LuxColors c) => Padding(
    padding: const EdgeInsets.only(left: 10, bottom: 8),
    child: Text(t, style: TextStyle(fontSize: 11, fontWeight: FontWeight.w600, letterSpacing: 0.6, color: c.inkSecondary)),
  );

  Future<void> _showAudit(BuildContext context) async {
    final c = LuxTheme.of(context);
    final raw = await NativeBridge.instance.invoke<Map<Object?, Object?>>('getPermissionAudit');
    if (!context.mounted) return;
    showModalBottomSheet<void>(
      context: context,
      backgroundColor: c.surface,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(28))),
      builder: (ctx) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(22, 16, 22, 24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text('Live Privacy Audit', style: Theme.of(ctx).textTheme.titleLarge),
              const SizedBox(height: 8),
              _auditRow('Network access', 'Blocked (zero INTERNET permission)', true, c),
              _auditRow('All Files Access', (raw?['allFilesAccess'] == true) ? 'Granted' : 'Not granted', raw?['allFilesAccess'] == true, c),
              _auditRow('Media Library', (raw?['mediaAccess'] == true) ? 'Granted' : 'Not granted', raw?['mediaAccess'] == true, c),
              _auditRow('Usage Stats', (raw?['usageStatsAccess'] == true) ? 'Granted' : 'Not granted', raw?['usageStatsAccess'] == true, c),
              _auditRow('Notifications', (raw?['notifications'] == true) ? 'Granted' : 'Not granted', raw?['notifications'] == true, c),
            ],
          ),
        ),
      ),
    );
  }

  Widget _auditRow(String k, String v, bool ok, LuxColors c) => ListTile(
    contentPadding: EdgeInsets.zero,
    title: Text(k, style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 14)),
    subtitle: Text(v, style: TextStyle(fontSize: 12, color: c.inkSecondary)),
    trailing: Icon(Icons.check_circle_rounded, color: ok ? c.emerald : c.inkTertiary, size: 20),
  );
}
