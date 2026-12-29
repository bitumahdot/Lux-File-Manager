import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/animations/lux_motion.dart';
import 'package:lux_file_manager/core/app_controller.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/features/shizuku/shizuku_screen.dart';
import 'package:lux_file_manager/features/system/system_screen.dart';
import 'package:lux_file_manager/services/native_bridge.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';
import 'package:lux_file_manager/widgets/lux_primitives.dart';

class ToolsScreen extends StatelessWidget {
  const ToolsScreen({super.key, required this.app, required this.onOpenFolder});
  final LuxAppController app;
  final ValueChanged<String> onOpenFolder;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    void push(Widget page) => Navigator.of(context).push(LuxMotion.pushRoute(page, reduceMotion: app.reduceMotion));

    return ListView(
      padding: const EdgeInsets.fromLTRB(18, 16, 18, 118),
      children: [
        Text('Tools', style: Theme.of(context).textTheme.displaySmall),
        Text('Shizuku, system telemetry, safe cleanup & verification', style: TextStyle(fontSize: 12, color: c.inkSecondary)),
        const SizedBox(height: 18),

        _groupTitle('SYSTEM & PRIVILEGED', c),
        LuxCard(
          child: Column(
            children: [
              _ToolRow(Icons.admin_panel_settings_outlined, c.emerald, 'Shizuku Manager', 'ADB-level restricted storage & props', () => push(ShizukuScreen(app: app))),
              Divider(height: 1, indent: 68, endIndent: 16, color: c.hairline),
              _ToolRow(Icons.memory_rounded, c.accent, 'System & Apps', 'Installed apps, battery & usage stats', () => push(SystemScreen(app: app))),
            ],
          ),
        ),
        const SizedBox(height: 20),

        _groupTitle('CLEANUP & INSIGHTS', c),
        LuxCard(
          child: Column(
            children: [
              _ToolRow(Icons.analytics_outlined, c.accent, 'Storage Analyzer', 'Inspect largest folders', () => push(_AnalyzerPage(onOpenFolder: onOpenFolder))),
              Divider(height: 1, indent: 68, endIndent: 16, color: c.hairline),
              _ToolRow(Icons.storage_outlined, c.amber, 'Large Files', 'Find files over 50 MB', () => push(_SimpleScanPage(title: 'Large Files', method: 'findLargeFiles', args: const {'minBytes': 50 * 1024 * 1024}))),
              Divider(height: 1, indent: 68, endIndent: 16, color: c.hairline),
              _ToolRow(Icons.file_copy_outlined, c.plum, 'Duplicate Finder', 'SHA-256 verified · manual cleanup', () => push(_DuplicatesPage())),
              Divider(height: 1, indent: 68, endIndent: 16, color: c.hairline),
              _ToolRow(Icons.folder_off_outlined, c.slate, 'Empty Folders', 'Review unused empty directories', () => push(_SimpleScanPage(title: 'Empty Folders', method: 'findEmptyFolders'))),
            ],
          ),
        ),
        const SizedBox(height: 20),

        _groupTitle('RECOVERY & SECURITY', c),
        LuxCard(
          child: Column(
            children: [
              _ToolRow(Icons.delete_sweep_outlined, c.danger, 'Recently Deleted', 'Restore or permanently erase Trash', () => push(TrashPage(app: app))),
              Divider(height: 1, indent: 68, endIndent: 16, color: c.hairline),
              _ToolRow(Icons.fingerprint_rounded, c.accent, 'Checksum Verifier', 'SHA-256, SHA-1 & MD5 verification', () => push(const _ChecksumPage())),
              Divider(height: 1, indent: 68, endIndent: 16, color: c.hairline),
              _ToolRow(Icons.bookmark_border_rounded, c.emerald, 'Bookmarks', 'Saved folder shortcuts', () => push(_BookmarksPage(onOpenFolder: onOpenFolder))),
            ],
          ),
        ),
      ],
    );
  }

  Widget _groupTitle(String t, LuxColors c) => Padding(
    padding: const EdgeInsets.only(left: 10, bottom: 8),
    child: Text(t, style: TextStyle(fontSize: 11, fontWeight: FontWeight.w600, letterSpacing: 0.6, color: c.inkSecondary)),
  );
}

class _ToolRow extends StatelessWidget {
  const _ToolRow(this.icon, this.tint, this.title, this.subtitle, this.onTap);
  final IconData icon;
  final Color tint;
  final String title;
  final String subtitle;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return InkWell(
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 13),
        child: Row(
          children: [
            Container(
              width: 40,
              height: 40,
              decoration: BoxDecoration(color: tint.withValues(alpha: 0.11), borderRadius: BorderRadius.circular(12)),
              child: Icon(icon, size: 20, color: tint),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(title, style: TextStyle(fontSize: 15, fontWeight: FontWeight.w600, color: c.inkPrimary)),
                  Text(subtitle, style: TextStyle(fontSize: 12, color: c.inkSecondary)),
                ],
              ),
            ),
            Icon(Icons.chevron_right_rounded, size: 18, color: c.inkTertiary),
          ],
        ),
      ),
    );
  }
}

class _AnalyzerPage extends StatefulWidget {
  const _AnalyzerPage({required this.onOpenFolder});
  final ValueChanged<String> onOpenFolder;

  @override
  State<_AnalyzerPage> createState() => _AnalyzerPageState();
}

class _AnalyzerPageState extends State<_AnalyzerPage> {
  List<Map<Object?, Object?>> _folders = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('analyzeStorage');
    if (!mounted) return;
    if (res == null || res['ok'] == false) {
      setState(() { _loading = false; _error = (res?['error'] as String?) ?? 'Storage analysis failed.'; });
    } else {
      setState(() { _loading = false; _folders = ((res['folders'] as List?) ?? []).cast<Map<Object?, Object?>>(); });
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
            LuxTopBar(title: 'Storage Analyzer', onBack: () => Navigator.pop(context)),
            Expanded(
              child: _loading
                  ? const LuxSkeletonList(rows: 7)
                  : _error != null
                      ? LuxEmptyState(icon: Icons.analytics_outlined, title: 'No Data', subtitle: _error!)
                      : ListView.separated(
                          padding: const EdgeInsets.all(18),
                          itemCount: _folders.length,
                          separatorBuilder: (ctx, i) => const SizedBox(height: 10),
                          itemBuilder: (ctx, i) {
                            final f = _folders[i];
                            final frac = ((f['fraction'] as num?)?.toDouble() ?? 0.0).clamp(0.0, 1.0);
                            return LuxCard(
                              radius: 18,
                              padding: const EdgeInsets.all(16),
                              onTap: () { Navigator.pop(context); widget.onOpenFolder((f['path'] as String?) ?? ''); },
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Row(
                                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                    children: [
                                      Text((f['name'] as String?) ?? '', style: const TextStyle(fontWeight: FontWeight.w600)),
                                      Text(LuxFormat.bytes((f['sizeBytes'] as num?)?.toInt() ?? 0), style: TextStyle(color: c.accent, fontWeight: FontWeight.w600)),
                                    ],
                                  ),
                                  const SizedBox(height: 8),
                                  LinearProgressIndicator(value: frac, minHeight: 5, borderRadius: BorderRadius.circular(3), color: c.accent, backgroundColor: c.surfaceMuted),
                                  const SizedBox(height: 5),
                                  Text('${f['fileCount']} files · ${(frac * 100).round()}%', style: TextStyle(fontSize: 12, color: c.inkSecondary)),
                                ],
                              ),
                            );
                          },
                        ),
            ),
          ],
        ),
      ),
    );
  }
}

class _SimpleScanPage extends StatefulWidget {
  const _SimpleScanPage({required this.title, required this.method, this.args});
  final String title;
  final String method;
  final Map<String, dynamic>? args;

  @override
  State<_SimpleScanPage> createState() => _SimpleScanPageState();
}

class _SimpleScanPageState extends State<_SimpleScanPage> {
  List<LuxFile> _items = [];
  bool _loading = true;

  @override
  void initState() { super.initState(); _load(); }

  Future<void> _load() async {
    final res = await NativeBridge.instance.invoke<List<Object?>>(widget.method, widget.args);
    if (mounted) setState(() { _items = (res ?? []).map((e) => LuxFile.fromMap(e as Map)).toList(); _loading = false; });
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Scaffold(
      backgroundColor: c.canvas,
      body: SafeArea(
        child: Column(
          children: [
            LuxTopBar(title: widget.title, subtitle: '${_items.length} found', onBack: () => Navigator.pop(context)),
            Expanded(
              child: _loading
                  ? const LuxSkeletonList(rows: 7)
                  : _items.isEmpty
                      ? const LuxEmptyState(icon: Icons.check_circle_outline_rounded, title: 'All Clean', subtitle: 'Nothing matched this scan.')
                      : ListView(
                          padding: const EdgeInsets.all(18),
                          children: [
                            LuxCard(
                              child: Column(
                                children: _items.map((f) => ListTile(
                                  title: Text(f.name, maxLines: 1, overflow: TextOverflow.ellipsis),
                                  subtitle: Text('${LuxFormat.bytes(f.sizeBytes)} · ${f.parentPath}', maxLines: 1, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 11.5, color: c.inkSecondary)),
                                  trailing: IconButton(
                                    icon: Icon(Icons.delete_outline_rounded, color: c.danger),
                                    onPressed: () async {
                                      await NativeBridge.instance.invoke(f.isDirectory ? 'deletePermanently' : 'moveToTrash', {'paths': [f.path]});
                                      _load();
                                    },
                                  ),
                                )).toList(),
                              ),
                            ),
                          ],
                        ),
            ),
          ],
        ),
      ),
    );
  }
}

class _DuplicatesPage extends StatefulWidget {
  @override
  State<_DuplicatesPage> createState() => _DuplicatesPageState();
}

class _DuplicatesPageState extends State<_DuplicatesPage> {
  List<Map<Object?, Object?>> _groups = [];
  bool _loading = true;

  @override
  void initState() { super.initState(); _load(); }

  Future<void> _load() async {
    final res = await NativeBridge.instance.invoke<List<Object?>>('findDuplicates', null, const Duration(seconds: 90));
    if (mounted) setState(() { _groups = (res ?? []).cast<Map<Object?, Object?>>(); _loading = false; });
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Scaffold(
      backgroundColor: c.canvas,
      body: SafeArea(
        child: Column(
          children: [
            LuxTopBar(title: 'Duplicate Finder', subtitle: 'Manual review only', onBack: () => Navigator.pop(context)),
            Expanded(
              child: _loading
                  ? const LuxSkeletonList(rows: 6)
                  : _groups.isEmpty
                      ? const LuxEmptyState(icon: Icons.file_copy_outlined, title: 'No Duplicates', subtitle: 'All scanned files have unique SHA-256 hashes.')
                      : ListView.separated(
                          padding: const EdgeInsets.all(18),
                          itemCount: _groups.length,
                          separatorBuilder: (ctx, i) => const SizedBox(height: 12),
                          itemBuilder: (ctx, i) {
                            final g = _groups[i];
                            final files = ((g['files'] as List?) ?? []).map((e) => LuxFile.fromMap(e as Map)).toList();
                            return LuxCard(
                              padding: const EdgeInsets.all(14),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text('${files.length} copies · ${LuxFormat.bytes((g['sizeBytes'] as num?)?.toInt() ?? 0)} each', style: TextStyle(fontWeight: FontWeight.w600, color: c.accent)),
                                  ...files.map((f) => ListTile(
                                    contentPadding: EdgeInsets.zero,
                                    title: Text(f.name, maxLines: 1, overflow: TextOverflow.ellipsis),
                                    subtitle: Text(f.parentPath, maxLines: 1, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 11.5, color: c.inkSecondary)),
                                    trailing: IconButton(
                                      icon: Icon(Icons.delete_outline_rounded, color: c.danger),
                                      onPressed: () async {
                                        await NativeBridge.instance.invoke('moveToTrash', {'paths': [f.path]});
                                        _load();
                                      },
                                    ),
                                  )),
                                ],
                              ),
                            );
                          },
                        ),
            ),
          ],
        ),
      ),
    );
  }
}

class TrashPage extends StatefulWidget {
  const TrashPage({super.key, required this.app});
  final LuxAppController app;

  @override
  State<TrashPage> createState() => _TrashPageState();
}

class _TrashPageState extends State<TrashPage> {
  List<Map<Object?, Object?>> _items = [];
  bool _loading = true;

  @override
  void initState() { super.initState(); _load(); }

  Future<void> _load() async {
    final res = await NativeBridge.instance.invoke<List<Object?>>('getTrashItems');
    if (mounted) setState(() { _items = (res ?? []).cast<Map<Object?, Object?>>(); _loading = false; });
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
              title: 'Recently Deleted',
              subtitle: '${_items.length} item(s)',
              onBack: () => Navigator.pop(context),
              actions: [
                if (_items.isNotEmpty)
                  TextButton(
                    onPressed: () async {
                      await NativeBridge.instance.invoke('emptyTrash');
                      _load();
                    },
                    child: Text('Empty', style: TextStyle(color: c.danger)),
                  ),
              ],
            ),
            Expanded(
              child: _loading
                  ? const LuxSkeletonList(rows: 5)
                  : _items.isEmpty
                      ? const LuxEmptyState(icon: Icons.delete_sweep_outlined, title: 'Trash is Empty', subtitle: 'Deleted files appear here for recovery.')
                      : ListView(
                          padding: const EdgeInsets.all(18),
                          children: [
                            LuxCard(
                              child: Column(
                                children: _items.map((item) => ListTile(
                                  title: Text((item['originalName'] as String?) ?? '', maxLines: 1, overflow: TextOverflow.ellipsis),
                                  subtitle: Text(LuxFormat.bytes((item['sizeBytes'] as num?)?.toInt() ?? 0), style: TextStyle(fontSize: 12, color: c.inkSecondary)),
                                  trailing: Row(
                                    mainAxisSize: MainAxisSize.min,
                                    children: [
                                      IconButton(
                                        icon: Icon(Icons.restore_from_trash_outlined, color: c.emerald),
                                        onPressed: () async {
                                          await NativeBridge.instance.invoke('restoreTrash', Map<String, dynamic>.from(item));
                                          _load();
                                        },
                                      ),
                                      IconButton(
                                        icon: Icon(Icons.delete_forever_outlined, color: c.danger),
                                        onPressed: () async {
                                          await NativeBridge.instance.invoke('deleteTrashForever', {'id': item['id'], 'trashPath': item['trashPath']});
                                          _load();
                                        },
                                      ),
                                    ],
                                  ),
                                )).toList(),
                              ),
                            ),
                          ],
                        ),
            ),
          ],
        ),
      ),
    );
  }
}

class _BookmarksPage extends StatefulWidget {
  const _BookmarksPage({required this.onOpenFolder});
  final ValueChanged<String> onOpenFolder;

  @override
  State<_BookmarksPage> createState() => _BookmarksPageState();
}

class _BookmarksPageState extends State<_BookmarksPage> {
  List<Map<Object?, Object?>> _items = [];
  bool _loading = true;

  @override
  void initState() { super.initState(); _load(); }

  Future<void> _load() async {
    final res = await NativeBridge.instance.invoke<List<Object?>>('getBookmarks');
    if (mounted) setState(() { _items = (res ?? []).cast<Map<Object?, Object?>>(); _loading = false; });
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    return Scaffold(
      backgroundColor: c.canvas,
      body: SafeArea(
        child: Column(
          children: [
            LuxTopBar(title: 'Bookmarks', onBack: () => Navigator.pop(context)),
            Expanded(
              child: _loading
                  ? const LuxSkeletonList(rows: 4)
                  : _items.isEmpty
                      ? const LuxEmptyState(icon: Icons.bookmark_border_rounded, title: 'No Bookmarks', subtitle: 'Bookmark folders from Browse.')
                      : ListView(
                          padding: const EdgeInsets.all(18),
                          children: [
                            LuxCard(
                              child: Column(
                                children: _items.map((b) => ListTile(
                                  title: Text((b['name'] as String?) ?? ''),
                                  subtitle: Text((b['path'] as String?) ?? '', maxLines: 1, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 12, color: c.inkSecondary)),
                                  onTap: () { Navigator.pop(context); widget.onOpenFolder((b['path'] as String?) ?? ''); },
                                  trailing: IconButton(
                                    icon: Icon(Icons.delete_outline_rounded, color: c.danger),
                                    onPressed: () async {
                                      await NativeBridge.instance.invoke('removeBookmark', {'path': b['path']});
                                      _load();
                                    },
                                  ),
                                )).toList(),
                              ),
                            ),
                          ],
                        ),
            ),
          ],
        ),
      ),
    );
  }
}

class _ChecksumPage extends StatefulWidget {
  const _ChecksumPage();

  @override
  State<_ChecksumPage> createState() => _ChecksumPageState();
}

class _ChecksumPageState extends State<_ChecksumPage> {
  final TextEditingController _pathCtrl = TextEditingController();
  final TextEditingController _expectedCtrl = TextEditingController();
  String _algorithm = 'SHA-256';
  String? _digest;
  String? _error;
  bool _busy = false;

  @override
  void dispose() {
    _pathCtrl.dispose();
    _expectedCtrl.dispose();
    super.dispose();
  }

  Future<void> _compute() async {
    final path = _pathCtrl.text.trim();
    if (path.isEmpty) {
      setState(() { _error = 'Enter a file path first.'; _digest = null; });
      return;
    }
    setState(() { _busy = true; _error = null; _digest = null; });
    try {
      final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>(
        'computeHash',
        {'path': path, 'algorithm': _algorithm},
        const Duration(seconds: 60),
      );
      if (!mounted) return;
      if (res == null || res['ok'] == false) {
        setState(() { _busy = false; _error = (res?['error'] as String?) ?? 'Checksum failed.'; });
      } else {
        setState(() { _busy = false; _digest = (res['hexDigest'] as String?) ?? ''; });
      }
    } catch (e) {
      if (mounted) setState(() { _busy = false; _error = e.toString().replaceFirst('Exception: ', ''); });
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final expected = _expectedCtrl.text.trim().toLowerCase();
    final actual = (_digest ?? '').toLowerCase();
    final hasMatch = expected.isNotEmpty && actual.isNotEmpty;
    final matched = hasMatch && expected == actual;

    return Scaffold(
      backgroundColor: c.canvas,
      body: SafeArea(
        child: Column(
          children: [
            LuxTopBar(title: 'Checksum Verifier', subtitle: 'Verify file integrity locally', onBack: () => Navigator.pop(context)),
            Expanded(
              child: ListView(
                padding: const EdgeInsets.all(18),
                children: [
                  LuxCard(
                    radius: 22,
                    padding: const EdgeInsets.all(18),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text('Algorithm', style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: c.inkSecondary)),
                        const SizedBox(height: 8),
                        Wrap(
                          spacing: 8,
                          children: ['SHA-256', 'SHA-1', 'MD5'].map((algo) => LuxPillChip(
                            label: algo,
                            selected: _algorithm == algo,
                            onTap: () => setState(() => _algorithm = algo),
                          )).toList(),
                        ),
                        const SizedBox(height: 16),
                        TextField(
                          controller: _pathCtrl,
                          decoration: InputDecoration(
                            labelText: 'Absolute file path',
                            hintText: '/storage/emulated/0/Download/file.zip',
                            filled: true,
                            fillColor: c.surfaceMuted,
                            border: OutlineInputBorder(borderRadius: BorderRadius.circular(14), borderSide: BorderSide.none),
                          ),
                        ),
                        const SizedBox(height: 12),
                        TextField(
                          controller: _expectedCtrl,
                          onChanged: (_) => setState(() {}),
                          decoration: InputDecoration(
                            labelText: 'Expected hash (optional)',
                            hintText: 'Paste expected hex digest to compare',
                            filled: true,
                            fillColor: c.surfaceMuted,
                            border: OutlineInputBorder(borderRadius: BorderRadius.circular(14), borderSide: BorderSide.none),
                          ),
                        ),
                        const SizedBox(height: 16),
                        SizedBox(
                          width: double.infinity,
                          child: FilledButton(
                            onPressed: _busy ? null : _compute,
                            child: Text(_busy ? 'Computing...' : 'Compute $_algorithm'),
                          ),
                        ),
                      ],
                    ),
                  ),
                  if (_error != null) ...[
                    const SizedBox(height: 14),
                    LuxCard(
                      radius: 18,
                      padding: const EdgeInsets.all(16),
                      child: Text(_error!, style: TextStyle(color: c.danger, fontSize: 13)),
                    ),
                  ],
                  if (_digest != null && _digest!.isNotEmpty) ...[
                    const SizedBox(height: 14),
                    LuxCard(
                      radius: 20,
                      padding: const EdgeInsets.all(18),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                            children: [
                              Text('$_algorithm Digest', style: TextStyle(fontSize: 13, fontWeight: FontWeight.w600, color: c.inkPrimary)),
                              if (hasMatch)
                                Container(
                                  padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                                  decoration: BoxDecoration(
                                    color: (matched ? c.emerald : c.danger).withValues(alpha: 0.14),
                                    borderRadius: BorderRadius.circular(999),
                                  ),
                                  child: Text(
                                    matched ? 'MATCH' : 'MISMATCH',
                                    style: TextStyle(fontSize: 11, fontWeight: FontWeight.w700, color: matched ? c.emerald : c.danger),
                                  ),
                                ),
                            ],
                          ),
                          const SizedBox(height: 10),
                          SelectableText(_digest!, style: TextStyle(fontSize: 12.5, fontFamily: 'monospace', color: c.inkPrimary)),
                        ],
                      ),
                    ),
                  ],
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

