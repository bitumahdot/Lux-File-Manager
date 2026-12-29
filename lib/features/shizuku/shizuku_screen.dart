import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/core/app_controller.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/services/native_bridge.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';
import 'package:lux_file_manager/widgets/lux_primitives.dart';

class ShizukuScreen extends StatefulWidget {
  const ShizukuScreen({super.key, required this.app});
  final LuxAppController app;

  @override
  State<ShizukuScreen> createState() => _ShizukuScreenState();
}

class _ShizukuScreenState extends State<ShizukuScreen> {
  String _currentPath = '/storage/emulated/0/Android/data';
  List<Map<Object?, Object?>> _entries = [];
  Map<Object?, Object?>? _props;
  String? _error;
  bool _loading = false;

  Future<void> _authorize() async {
    final err = await widget.app.requestShizuku();
    if (!mounted) return;
    if (err != null) {
      showLuxToast(context, err);
    } else {
      showLuxToast(context, 'Checking Shizuku authorization...');
      await _browse(_currentPath);
    }
  }

  Future<void> _browse(String path) async {
    setState(() { _loading = true; _error = null; _currentPath = path; });
    try {
      final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('shizukuListDir', {
        'path': path,
        'showHidden': widget.app.showHidden,
      });
      if (!mounted) return;
      if (res == null || res['ok'] == false) {
        setState(() { _loading = false; _entries = []; _error = (res?['error'] as String?) ?? 'Shizuku listing unavailable.'; });
      } else {
        setState(() { _loading = false; _entries = ((res['items'] as List?) ?? []).cast<Map<Object?, Object?>>(); });
      }
    } catch (e) {
      if (mounted) setState(() { _loading = false; _error = e.toString().replaceFirst('Exception: ', ''); });
    }
  }

  Future<void> _loadProps() async {
    setState(() { _loading = true; _error = null; });
    final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('shizukuDeviceProps');
    if (!mounted) return;
    if (res == null || res['ok'] == false) {
      setState(() { _loading = false; _error = (res?['error'] as String?) ?? 'Cannot read privileged properties.'; });
    } else {
      setState(() { _loading = false; _props = res; });
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Scaffold(
      backgroundColor: c.canvas,
      body: SafeArea(
        child: ListenableBuilder(
          listenable: widget.app,
          builder: (context, _) {
            final sh = widget.app.shizuku;
            final badgeColor = sh.isReady ? c.emerald : (sh.installed ? c.amber : c.danger);
            return Column(
              children: [
                LuxTopBar(
                  title: 'Shizuku',
                  subtitle: 'Authorized ADB-level operations (no root required)',
                  onBack: () => Navigator.pop(context),
                  actions: [
                    LuxCircleButton(icon: Icons.refresh_rounded, tooltip: 'Refresh status', onTap: widget.app.refreshShizuku),
                  ],
                ),
                Expanded(
                  child: ListView(
                    padding: const EdgeInsets.fromLTRB(18, 6, 18, 32),
                    children: [
                      // Live Connection Card
                      LuxCard(
                        radius: 24,
                        padding: const EdgeInsets.all(20),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Row(
                              children: [
                                Container(
                                  width: 48,
                                  height: 48,
                                  decoration: BoxDecoration(color: badgeColor.withValues(alpha: 0.12), borderRadius: BorderRadius.circular(14)),
                                  child: Icon(Icons.admin_panel_settings_outlined, size: 25, color: badgeColor),
                                ),
                                const SizedBox(width: 14),
                                Expanded(
                                  child: Column(
                                    crossAxisAlignment: CrossAxisAlignment.start,
                                    children: [
                                      Text(sh.label, style: Theme.of(context).textTheme.titleMedium),
                                      Text(
                                        sh.isReady
                                            ? 'API v${sh.version} · UserService ${sh.serviceBound ? 'Bound' : 'Standby'} · UID ${sh.uid}'
                                            : sh.installed
                                                ? 'Start Shizuku via Wireless Debugging or ADB'
                                                : 'Install Shizuku from Play Store or GitHub',
                                        style: TextStyle(fontSize: 12, color: c.inkSecondary),
                                      ),
                                    ],
                                  ),
                                ),
                              ],
                            ),
                            const SizedBox(height: 16),
                            Row(
                              children: [
                                Expanded(
                                  child: FilledButton(
                                    onPressed: _authorize,
                                    child: Text(sh.isReady ? 'Reconnect UserService' : 'Request Authorization'),
                                  ),
                                ),
                                const SizedBox(width: 10),
                                OutlinedButton(
                                  onPressed: sh.isReady ? _loadProps : null,
                                  child: const Text('Device Props'),
                                ),
                              ],
                            ),
                          ],
                        ),
                      ),
                      const SizedBox(height: 18),

                      const LuxSectionHeader(title: 'Restricted Storage'),
                      const SizedBox(height: 10),
                      Row(
                        children: [
                          LuxPillChip(label: 'Android/data', selected: _currentPath.endsWith('/data'), icon: Icons.folder_outlined, onTap: () => _browse('/storage/emulated/0/Android/data')),
                          const SizedBox(width: 8),
                          LuxPillChip(label: 'Android/obb', selected: _currentPath.endsWith('/obb'), icon: Icons.folder_outlined, onTap: () => _browse('/storage/emulated/0/Android/obb')),
                        ],
                      ),
                      const SizedBox(height: 12),

                      if (_props != null) ...[
                        LuxCard(
                          padding: const EdgeInsets.all(16),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text('Privileged Context', style: Theme.of(context).textTheme.titleMedium),
                              const SizedBox(height: 6),
                              Text('UID: ${_props!['uid']} · SELinux: ${_props!['selinux']}', style: TextStyle(fontSize: 12, fontFamily: 'monospace', color: c.inkSecondary)),
                              const SizedBox(height: 8),
                              ...((_props!['props'] as Map?) ?? {}).entries.map((e) => Padding(
                                padding: const EdgeInsets.symmetric(vertical: 2),
                                child: Text('${e.key}: ${e.value}', style: TextStyle(fontSize: 12, color: c.inkPrimary)),
                              )),
                            ],
                          ),
                        ),
                        const SizedBox(height: 14),
                      ],

                      if (_loading)
                        const LuxSkeletonList(rows: 5)
                      else if (_error != null)
                        LuxCard(
                          padding: const EdgeInsets.all(18),
                          child: Row(
                            children: [
                              Icon(Icons.info_outline_rounded, color: c.amber),
                              const SizedBox(width: 12),
                              Expanded(child: Text(_error!, style: TextStyle(fontSize: 13, color: c.inkPrimary))),
                            ],
                          ),
                        )
                      else if (_entries.isNotEmpty)
                        LuxCard(
                          child: Column(
                            children: List.generate(_entries.length, (i) {
                              final e = _entries[i];
                              final isDir = (e['isDirectory'] as bool?) ?? false;
                              final path = (e['path'] as String?) ?? '';
                              return ListTile(
                                leading: Icon(isDir ? Icons.folder_rounded : Icons.insert_drive_file_outlined, color: isDir ? c.cobalt : c.slate),
                                title: Text((e['name'] as String?) ?? '', maxLines: 1, overflow: TextOverflow.ellipsis),
                                subtitle: Text(isDir ? '${e['childCount'] ?? 0} items' : LuxFormat.bytes((e['sizeBytes'] as num?)?.toInt() ?? 0), style: TextStyle(fontSize: 12, color: c.inkSecondary)),
                                onTap: isDir ? () => _browse(path) : null,
                              );
                            }),
                          ),
                        ),
                    ],
                  ),
                ),
              ],
            );
          },
        ),
      ),
    );
  }
}
