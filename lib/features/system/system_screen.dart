import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/core/app_controller.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/services/native_bridge.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';
import 'package:lux_file_manager/widgets/lux_primitives.dart';

class SystemScreen extends StatefulWidget {
  const SystemScreen({super.key, required this.app});
  final LuxAppController app;

  @override
  State<SystemScreen> createState() => _SystemScreenState();
}

class _SystemScreenState extends State<SystemScreen> {
  final TextEditingController _search = TextEditingController();
  int _section = 0; // 0 = Apps, 1 = Battery, 2 = Usage
  bool _includeSystem = false;
  bool _loading = true;
  List<Map<Object?, Object?>> _apps = [];
  Map<Object?, Object?>? _battery;
  Map<Object?, Object?>? _usage;

  @override
  void initState() {
    super.initState();
    _loadSection(0);
  }

  @override
  void dispose() { _search.dispose(); super.dispose(); }

  Future<void> _loadSection(int s) async {
    setState(() { _section = s; _loading = true; });
    try {
      if (s == 0) {
        final raw = await NativeBridge.instance.invoke<List<Object?>>('getInstalledApps', {'includeSystem': _includeSystem});
        if (mounted) setState(() { _apps = (raw ?? []).cast<Map<Object?, Object?>>(); _loading = false; });
      } else if (s == 1) {
        final raw = await NativeBridge.instance.invoke<Map<Object?, Object?>>('getBatteryInfo');
        if (mounted) setState(() { _battery = raw; _loading = false; });
      } else {
        final raw = await NativeBridge.instance.invoke<Map<Object?, Object?>>('getUsageStats');
        if (mounted) setState(() { _usage = raw; _loading = false; });
      }
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Scaffold(
      backgroundColor: c.canvas,
      body: SafeArea(
        child: Column(
          children: [
            LuxTopBar(
              title: 'System & Apps',
              subtitle: 'PackageManager · Battery · UsageStats',
              onBack: () => Navigator.pop(context),
            ),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 18),
              child: Row(
                children: [
                  LuxPillChip(label: 'Apps', selected: _section == 0, onTap: () => _loadSection(0)),
                  const SizedBox(width: 8),
                  LuxPillChip(label: 'Battery', selected: _section == 1, onTap: () => _loadSection(1)),
                  const SizedBox(width: 8),
                  LuxPillChip(label: 'Usage', selected: _section == 2, onTap: () => _loadSection(2)),
                ],
              ),
            ),
            const SizedBox(height: 12),
            Expanded(
              child: _loading
                  ? const LuxSkeletonList(rows: 7)
                  : _section == 0
                      ? _buildApps(c)
                      : _section == 1
                          ? _buildBattery(c)
                          : _buildUsage(c),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildApps(LuxColors c) {
    final q = _search.text.trim().toLowerCase();
    final filtered = q.isEmpty ? _apps : _apps.where((a) => ((a['appName'] as String?) ?? '').toLowerCase().contains(q) || ((a['packageName'] as String?) ?? '').toLowerCase().contains(q)).toList();
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(18, 0, 18, 10),
          child: Row(
            children: [
              Expanded(child: LuxSearchBar(controller: _search, hint: 'Search installed apps', onChanged: (_) => setState(() {}))),
              const SizedBox(width: 8),
              LuxPillChip(
                label: _includeSystem ? 'All' : 'User',
                selected: _includeSystem,
                onTap: () { _includeSystem = !_includeSystem; _loadSection(0); },
              ),
            ],
          ),
        ),
        Expanded(
          child: ListView(
            padding: const EdgeInsets.fromLTRB(18, 0, 18, 28),
            children: [
              LuxCard(
                child: Column(
                  children: List.generate(filtered.length, (i) {
                    final a = filtered[i];
                    final pkg = (a['packageName'] as String?) ?? '';
                    return Column(
                      children: [
                        ListTile(
                          leading: Container(
                            width: 40,
                            height: 40,
                            decoration: BoxDecoration(color: c.accentSoft, borderRadius: BorderRadius.circular(11)),
                            child: Icon(Icons.apps_rounded, color: c.accent, size: 20),
                          ),
                          title: Text((a['appName'] as String?) ?? pkg, maxLines: 1, overflow: TextOverflow.ellipsis, style: const TextStyle(fontWeight: FontWeight.w500)),
                          subtitle: Text('$pkg · v${a['versionName']} · ${LuxFormat.bytes((a['apkSizeBytes'] as num?)?.toInt() ?? 0)}', maxLines: 1, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 11.5, color: c.inkSecondary)),
                          onTap: () => _showAppSheet(a),
                        ),
                        if (i < filtered.length - 1) Divider(height: 1, indent: 68, endIndent: 16, color: c.hairline),
                      ],
                    );
                  }),
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }

  void _showAppSheet(Map<Object?, Object?> app) {
    final c = LuxTheme.of(context);
    final pkg = (app['packageName'] as String?) ?? '';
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
              Text((app['appName'] as String?) ?? pkg, style: Theme.of(ctx).textTheme.titleLarge),
              Text('$pkg · v${app['versionName']} · Target SDK ${app['targetSdk']}', style: TextStyle(fontSize: 12, color: c.inkSecondary)),
              const SizedBox(height: 14),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  FilledButton(onPressed: () { Navigator.pop(ctx); NativeBridge.instance.invoke('launchApp', {'packageName': pkg}); }, child: const Text('Launch')),
                  OutlinedButton(onPressed: () { Navigator.pop(ctx); NativeBridge.instance.invoke('openAppDetails', {'packageName': pkg}); }, child: const Text('App Info')),
                  OutlinedButton(
                    onPressed: () async {
                      Navigator.pop(ctx);
                      final r = await NativeBridge.instance.invoke<Map<Object?, Object?>>('exportApk', {'packageName': pkg});
                      if (mounted) showLuxToast(context, r != null && r['ok'] == true ? 'Exported to Downloads/Lux_APK_Backups' : (r?['error'] as String? ?? 'Export failed'));
                    },
                    child: const Text('Export APK'),
                  ),
                  if (widget.app.shizuku.isReady)
                    OutlinedButton(
                      onPressed: () async {
                        final r = await NativeBridge.instance.invoke<Map<Object?, Object?>>('shizukuPackageDataInfo', {'packageName': pkg});
                        if (ctx.mounted) Navigator.pop(ctx);
                        if (mounted && r != null && r['ok'] == true) {
                          showLuxToast(context, 'Data: ${LuxFormat.bytes((r['androidDataBytes'] as num?)?.toInt() ?? 0)} · OBB: ${LuxFormat.bytes((r['androidObbBytes'] as num?)?.toInt() ?? 0)}');
                        }
                      },
                      child: const Text('Shizuku Data Size'),
                    ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildBattery(LuxColors c) {
    final b = _battery;
    if (b == null) return const LuxEmptyState(icon: Icons.battery_unknown_rounded, title: 'Battery Unavailable', subtitle: 'Could not read battery telemetry.');
    final pct = (b['levelPercent'] as num?)?.toInt() ?? 0;
    return ListView(
      padding: const EdgeInsets.all(18),
      children: [
        LuxCard(
          radius: 24,
          padding: const EdgeInsets.all(22),
          child: Row(
            children: [
              LuxStorageRing(fraction: (pct / 100.0).clamp(0.0, 1.0), centerText: '$pct%', subText: (b['status'] as String?) ?? '', size: 96),
              const SizedBox(width: 20),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text((b['deviceModel'] as String?) ?? 'Android Device', style: Theme.of(context).textTheme.titleMedium),
                    Text((b['androidVersion'] as String?) ?? '', style: TextStyle(fontSize: 12.5, color: c.inkSecondary)),
                    const SizedBox(height: 8),
                    Text('Health: ${b['health']} · ${b['temperatureC']} °C', style: const TextStyle(fontSize: 13)),
                    Text('Voltage: ${b['voltageMv']} mV · ${b['powerSource']}', style: const TextStyle(fontSize: 13)),
                    Text('Technology: ${b['technology']}', style: TextStyle(fontSize: 12.5, color: c.inkSecondary)),
                  ],
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }

  Widget _buildUsage(LuxColors c) {
    if (_usage == null || _usage!['ok'] == false) {
      return LuxEmptyState(
        icon: Icons.bar_chart_rounded,
        title: 'Usage Access Needed',
        subtitle: (_usage?['error'] as String?) ?? 'Enable Usage Access to inspect daily app screen time.',
        actionLabel: 'Grant Usage Access',
        onAction: () => NativeBridge.instance.invoke('openUsageStatsSettings'),
      );
    }
    final list = ((_usage!['stats'] as List?) ?? []).cast<Map<Object?, Object?>>();
    if (list.isEmpty) return const LuxEmptyState(icon: Icons.bar_chart_rounded, title: 'No Usage Data', subtitle: 'No foreground usage recorded in the past 24 hours.');
    return ListView(
      padding: const EdgeInsets.fromLTRB(18, 0, 18, 28),
      children: [
        LuxCard(
          child: Column(
            children: list.map((s) {
              final ms = (s['foregroundMillis'] as num?)?.toInt() ?? 0;
              final mins = (ms / 60000).round();
              return ListTile(
                title: Text((s['appName'] as String?) ?? (s['packageName'] as String? ?? '')),
                subtitle: Text((s['packageName'] as String?) ?? '', style: TextStyle(fontSize: 11.5, color: c.inkSecondary)),
                trailing: Text('${mins}m', style: TextStyle(fontWeight: FontWeight.w600, color: c.accent)),
              );
            }).toList(),
          ),
        ),
      ],
    );
  }
}
