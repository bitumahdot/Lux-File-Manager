import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/animations/lux_motion.dart';
import 'package:lux_file_manager/core/app_controller.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/features/categories/categories_screen.dart';
import 'package:lux_file_manager/features/settings/settings_screen.dart';
import 'package:lux_file_manager/features/shizuku/shizuku_screen.dart';
import 'package:lux_file_manager/features/system/system_screen.dart';
import 'package:lux_file_manager/services/native_bridge.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';
import 'package:lux_file_manager/widgets/file_widgets.dart';
import 'package:lux_file_manager/widgets/lux_primitives.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key, required this.app, required this.onOpenFolder, required this.onOpenTab});
  final LuxAppController app;
  final ValueChanged<String> onOpenFolder;
  final ValueChanged<int> onOpenTab;

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  bool _loading = true;
  String? _error;
  int _totalBytes = 0;
  int _usedBytes = 0;
  int _freeBytes = 0;
  Map<String, ({int count, int size})> _breakdown = {};
  List<LuxFile> _quickFolders = [];
  List<LuxFile> _recents = [];
  List<LuxFile> _favorites = [];

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final raw = await NativeBridge.instance.invoke<Map<Object?, Object?>>('getDashboard');
      if (raw == null || !mounted) { setState(() => _loading = false); return; }
      final bdRaw = (raw['breakdown'] as Map?) ?? {};
      final bd = <String, ({int count, int size})>{};
      bdRaw.forEach((k, v) {
        if (v is Map) {
          bd[k.toString()] = (
            count: (v['count'] as num?)?.toInt() ?? 0,
            size: (v['sizeBytes'] as num?)?.toInt() ?? 0,
          );
        }
      });
      setState(() {
        _totalBytes = (raw['totalBytes'] as num?)?.toInt() ?? 0;
        _usedBytes = (raw['usedBytes'] as num?)?.toInt() ?? 0;
        _freeBytes = (raw['freeBytes'] as num?)?.toInt() ?? 0;
        _breakdown = bd;
        _quickFolders = ((raw['quickFolders'] as List?) ?? []).map((e) => LuxFile.fromMap(e as Map)).toList();
        _recents = ((raw['recentFiles'] as List?) ?? []).map((e) => LuxFile.fromMap(e as Map)).toList();
        _favorites = ((raw['favorites'] as List?) ?? []).map((e) => LuxFile.fromMap(e as Map)).toList();
        _loading = false;
      });
    } catch (e) {
      if (mounted) setState(() { _loading = false; _error = e.toString().replaceFirst('Exception: ', ''); });
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final fraction = _totalBytes > 0 ? (_usedBytes / _totalBytes).clamp(0.0, 1.0) : 0.0;
    final pct = (fraction * 100).round();

    return RefreshIndicator(
      onRefresh: _load,
      color: c.accent,
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(parent: BouncingScrollPhysics()),
        padding: const EdgeInsets.fromLTRB(18, 14, 18, 118),
        children: [
          Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text('Lux Files', style: Theme.of(context).textTheme.displaySmall),
                    Text('Hybrid Flutter · Kotlin · Shizuku', style: TextStyle(fontSize: 12, color: c.inkSecondary)),
                  ],
                ),
              ),
              LuxCircleButton(icon: Icons.refresh_rounded, tooltip: 'Refresh', onTap: _load),
              const SizedBox(width: 8),
              LuxCircleButton(
                icon: Icons.settings_outlined,
                tooltip: 'Settings',
                onTap: () => Navigator.of(context).push(
                  LuxMotion.pushRoute(SettingsScreen(app: widget.app), reduceMotion: widget.app.reduceMotion),
                ),
              ),
            ],
          ),
          const SizedBox(height: 16),

          // Hero Storage Overview Card
          LuxCard(
            radius: 24,
            padding: const EdgeInsets.all(20),
            onTap: () => widget.onOpenTab(3),
            child: Column(
              children: [
                Row(
                  children: [
                    LuxStorageRing(fraction: fraction, centerText: '$pct%', subText: 'used', size: 84),
                    const SizedBox(width: 18),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                            children: [
                              Text('Internal Storage', style: Theme.of(context).textTheme.titleLarge),
                              Icon(Icons.chevron_right_rounded, size: 20, color: c.inkTertiary),
                            ],
                          ),
                          const SizedBox(height: 3),
                          Text(
                            '${LuxFormat.bytes(_usedBytes)} of ${LuxFormat.bytes(_totalBytes)}',
                            style: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w600, color: c.inkPrimary),
                          ),
                          Text('${LuxFormat.bytes(_freeBytes)} available', style: TextStyle(fontSize: 12, color: c.inkSecondary)),
                          const SizedBox(height: 10),
                          _SegmentedBar(totalBytes: _totalBytes, breakdown: _breakdown),
                        ],
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 14),
                Divider(color: c.hairline, height: 1),
                const SizedBox(height: 12),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    _LegendItem('Images', c.amber, _breakdown['IMAGES']?.size ?? 0),
                    _LegendItem('Videos', c.plum, _breakdown['VIDEOS']?.size ?? 0),
                    _LegendItem('Audio', c.berry, _breakdown['AUDIO']?.size ?? 0),
                    _LegendItem('Docs', c.accent, _breakdown['DOCUMENTS']?.size ?? 0),
                  ],
                ),
              ],
            ),
          ),
          const SizedBox(height: 12),

          // Live Shizuku + System Strip
          Row(
            children: [
              Expanded(
                child: ListenableBuilder(
                  listenable: widget.app,
                  builder: (context, _) {
                    final sh = widget.app.shizuku;
                    final color = sh.isReady ? c.emerald : (sh.installed ? c.amber : c.inkSecondary);
                    return LuxCard(
                      radius: 18,
                      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 13),
                      onTap: () => Navigator.of(context).push(
                        LuxMotion.pushRoute(ShizukuScreen(app: widget.app), reduceMotion: widget.app.reduceMotion),
                      ),
                      child: Row(
                        children: [
                          Container(
                            width: 34,
                            height: 34,
                            decoration: BoxDecoration(color: color.withValues(alpha: 0.12), borderRadius: BorderRadius.circular(10)),
                            child: Icon(Icons.admin_panel_settings_outlined, size: 18, color: color),
                          ),
                          const SizedBox(width: 10),
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text('Shizuku', style: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w600, color: c.inkPrimary)),
                                Text(sh.isReady ? 'Authorized' : sh.running ? 'Tap to grant' : 'Offline', style: TextStyle(fontSize: 11.5, color: color)),
                              ],
                            ),
                          ),
                        ],
                      ),
                    );
                  },
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: LuxCard(
                  radius: 18,
                  padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 13),
                  onTap: () => Navigator.of(context).push(
                    LuxMotion.pushRoute(SystemScreen(app: widget.app), reduceMotion: widget.app.reduceMotion),
                  ),
                  child: Row(
                    children: [
                      Container(
                        width: 34,
                        height: 34,
                        decoration: BoxDecoration(color: c.accentSoft, borderRadius: BorderRadius.circular(10)),
                        child: Icon(Icons.memory_rounded, size: 18, color: c.accent),
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text('System', style: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w600, color: c.inkPrimary)),
                            Text('Apps & battery', style: TextStyle(fontSize: 11.5, color: c.inkSecondary)),
                          ],
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 20),

          // Quick Access Folders
          if (_quickFolders.isNotEmpty) ...[
            const LuxSectionHeader(title: 'Quick Access'),
            const SizedBox(height: 10),
            GridView.builder(
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                crossAxisCount: 2,
                mainAxisSpacing: 10,
                crossAxisSpacing: 10,
                mainAxisExtent: 64,
              ),
              itemCount: _quickFolders.length,
              itemBuilder: (context, i) {
                final f = _quickFolders[i];
                return LuxCard(
                  radius: 18,
                  padding: const EdgeInsets.symmetric(horizontal: 13, vertical: 10),
                  onTap: () => widget.onOpenFolder(f.path),
                  child: Row(
                    children: [
                      Container(
                        width: 36,
                        height: 36,
                        decoration: BoxDecoration(color: c.accentSoft, borderRadius: BorderRadius.circular(10)),
                        child: Icon(Icons.folder_rounded, size: 19, color: c.cobalt),
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          mainAxisAlignment: MainAxisAlignment.center,
                          children: [
                            Text(f.name, maxLines: 1, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w600, color: c.inkPrimary)),
                            Text('${f.childCount} items', style: TextStyle(fontSize: 11.5, color: c.inkSecondary)),
                          ],
                        ),
                      ),
                    ],
                  ),
                );
              },
            ),
            const SizedBox(height: 20),
          ],

          // Favorites Horizontal Row
          if (_favorites.isNotEmpty) ...[
            const LuxSectionHeader(title: 'Favorites'),
            const SizedBox(height: 10),
            SizedBox(
              height: 44,
              child: ListView.separated(
                scrollDirection: Axis.horizontal,
                itemCount: _favorites.length,
                separatorBuilder: (ctx, i) => const SizedBox(width: 8),
                itemBuilder: (context, i) {
                  final f = _favorites[i];
                  return LuxPillChip(
                    label: f.name,
                    selected: false,
                    icon: Icons.star_rounded,
                    onTap: () => f.isDirectory ? widget.onOpenFolder(f.path) : openLuxFile(context, f, widget.app),
                  );
                },
              ),
            ),
            const SizedBox(height: 20),
          ],

          // Recents Card
          LuxSectionHeader(
            title: 'Recent Files',
            actionLabel: 'See All',
            onAction: () => Navigator.of(context).push(
              LuxMotion.pushRoute(
                CategoryDetailPage(title: 'Recent Files', category: 'ALL', app: widget.app, onOpenFolder: widget.onOpenFolder),
                reduceMotion: widget.app.reduceMotion,
              ),
            ),
          ),
          const SizedBox(height: 10),
          LuxCard(
            radius: 22,
            child: _loading && _recents.isEmpty
                ? const LuxSkeletonList(rows: 4)
                : _error != null
                    ? Padding(padding: const EdgeInsets.all(20), child: Text(_error!, style: TextStyle(color: c.danger)))
                    : _recents.isEmpty
                        ? const Padding(
                            padding: EdgeInsets.all(24),
                            child: Center(child: Text('No recent files indexed yet.')),
                          )
                        : Column(
                            children: List.generate(_recents.take(8).length, (i) {
                              final f = _recents[i];
                              return Column(
                                children: [
                                  FileListTile(
                                    file: f,
                                    compact: widget.app.compactMode,
                                    onTap: () => openLuxFile(context, f, widget.app),
                                    onMore: () => showFileActionSheet(
                                      context: context,
                                      file: f,
                                      app: widget.app,
                                      onChanged: _load,
                                      onOpenFolder: widget.onOpenFolder,
                                    ),
                                  ),
                                  if (i < _recents.take(8).length - 1)
                                    Divider(height: 1, indent: 70, endIndent: 16, color: c.hairline),
                                ],
                              );
                            }),
                          ),
          ),
        ],
      ),
    );
  }
}

class _SegmentedBar extends StatelessWidget {
  const _SegmentedBar({required this.totalBytes, required this.breakdown});
  final int totalBytes;
  final Map<String, ({int count, int size})> breakdown;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final t = totalBytes > 0 ? totalBytes.toDouble() : 1.0;
    final iF = ((breakdown['IMAGES']?.size ?? 0) / t).clamp(0.0, 1.0);
    final vF = ((breakdown['VIDEOS']?.size ?? 0) / t).clamp(0.0, 1.0);
    final aF = ((breakdown['AUDIO']?.size ?? 0) / t).clamp(0.0, 1.0);
    final dF = ((breakdown['DOCUMENTS']?.size ?? 0) / t).clamp(0.0, 1.0);
    final rem = (1.0 - (iF + vF + aF + dF)).clamp(0.01, 1.0);
    return ClipRRect(
      borderRadius: BorderRadius.circular(3),
      child: SizedBox(
        height: 6,
        child: Row(
          children: [
            if (iF > 0.005) Expanded(flex: (iF * 1000).round().clamp(1, 1000), child: Container(color: c.amber)),
            if (vF > 0.005) Expanded(flex: (vF * 1000).round().clamp(1, 1000), child: Container(color: c.plum)),
            if (aF > 0.005) Expanded(flex: (aF * 1000).round().clamp(1, 1000), child: Container(color: c.berry)),
            if (dF > 0.005) Expanded(flex: (dF * 1000).round().clamp(1, 1000), child: Container(color: c.accent)),
            Expanded(flex: (rem * 1000).round().clamp(1, 1000), child: Container(color: c.surfaceMuted)),
          ],
        ),
      ),
    );
  }
}

class _LegendItem extends StatelessWidget {
  const _LegendItem(this.label, this.color, this.bytes);
  final String label;
  final Color color;
  final int bytes;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Row(
      children: [
        Container(width: 7, height: 7, decoration: BoxDecoration(color: color, shape: BoxShape.circle)),
        const SizedBox(width: 5),
        Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(label, style: TextStyle(fontSize: 10.5, color: c.inkSecondary)),
            Text(LuxFormat.bytes(bytes), style: TextStyle(fontSize: 11, fontWeight: FontWeight.w600, color: c.inkPrimary)),
          ],
        ),
      ],
    );
  }
}
