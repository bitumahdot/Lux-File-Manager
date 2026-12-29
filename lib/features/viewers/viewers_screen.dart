import 'dart:io';
import 'dart:typed_data';
import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/services/native_bridge.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';
import 'package:lux_file_manager/widgets/lux_primitives.dart';

class ImageViewerPage extends StatelessWidget {
  const ImageViewerPage({super.key, required this.file});
  final LuxFile file;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: Colors.black,
      body: SafeArea(
        child: Stack(
          children: [
            Center(
              child: InteractiveViewer(
                minScale: 1.0,
                maxScale: 5.0,
                child: Image.file(
                  File(file.path),
                  fit: BoxFit.contain,
                  errorBuilder: (ctx, err, stack) => const Text('Unable to decode image.', style: TextStyle(color: Colors.white70)),
                ),
              ),
            ),
            Positioned(
              top: 10,
              left: 16,
              right: 16,
              child: Row(
                children: [
                  LuxCircleButton(icon: Icons.arrow_back_ios_new_rounded, tooltip: 'Back', color: Colors.black54, iconColor: Colors.white, onTap: () => Navigator.pop(context)),
                  const SizedBox(width: 12),
                  Expanded(child: Text(file.name, maxLines: 1, overflow: TextOverflow.ellipsis, style: const TextStyle(color: Colors.white, fontSize: 15.5, fontWeight: FontWeight.w600))),
                  LuxCircleButton(icon: Icons.ios_share_rounded, tooltip: 'Share', color: Colors.black54, iconColor: Colors.white, onTap: () => NativeBridge.instance.invoke('shareFiles', {'paths': [file.path]})),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class PdfViewerPage extends StatefulWidget {
  const PdfViewerPage({super.key, required this.file});
  final LuxFile file;

  @override
  State<PdfViewerPage> createState() => _PdfViewerPageState();
}

class _PdfViewerPageState extends State<PdfViewerPage> {
  int _pageCount = 0;
  int _pageIndex = 0;
  Uint8List? _pageBytes;
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _loadPage(0);
  }

  Future<void> _loadPage(int idx) async {
    setState(() { _loading = true; _error = null; });
    final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('renderPdfPage', {'path': widget.file.path, 'pageIndex': idx});
    if (!mounted) return;
    if (res == null || res['ok'] == false) {
      setState(() { _loading = false; _error = (res?['error'] as String?) ?? 'Cannot render PDF.'; });
      return;
    }
    setState(() {
      _loading = false;
      _pageCount = (res['pageCount'] as num?)?.toInt() ?? 1;
      _pageIndex = (res['pageIndex'] as num?)?.toInt() ?? 0;
      _pageBytes = res['bytes'] as Uint8List?;
    });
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
              title: widget.file.name,
              subtitle: _pageCount > 0 ? 'Page ${_pageIndex + 1} of $_pageCount' : 'PDF Document',
              onBack: () => Navigator.pop(context),
              actions: [
                LuxCircleButton(icon: Icons.open_in_new_rounded, tooltip: 'Open externally', onTap: () => NativeBridge.instance.invoke('openWith', {'path': widget.file.path})),
              ],
            ),
            Expanded(
              child: Container(
                color: const Color(0xFF1F1F24),
                width: double.infinity,
                child: _error != null
                    ? LuxEmptyState(icon: Icons.picture_as_pdf_outlined, title: 'PDF Unavailable', subtitle: _error!)
                    : _loading && _pageBytes == null
                        ? const Center(child: CircularProgressIndicator(color: Colors.white))
                        : InteractiveViewer(
                            maxScale: 4.0,
                            child: Center(child: Image.memory(_pageBytes!, fit: BoxFit.contain)),
                          ),
              ),
            ),
            if (_pageCount > 1)
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 8),
                child: Row(
                  children: [
                    IconButton(onPressed: _pageIndex > 0 ? () => _loadPage(_pageIndex - 1) : null, icon: const Icon(Icons.chevron_left_rounded)),
                    Expanded(
                      child: Slider(
                        value: _pageIndex.toDouble(),
                        max: (_pageCount - 1).toDouble(),
                        onChanged: (v) => _loadPage(v.round()),
                      ),
                    ),
                    IconButton(onPressed: _pageIndex < _pageCount - 1 ? () => _loadPage(_pageIndex + 1) : null, icon: const Icon(Icons.chevron_right_rounded)),
                  ],
                ),
              ),
          ],
        ),
      ),
    );
  }
}

class DocumentViewerPage extends StatefulWidget {
  const DocumentViewerPage({super.key, required this.file});
  final LuxFile file;

  @override
  State<DocumentViewerPage> createState() => _DocumentViewerPageState();
}

class _DocumentViewerPageState extends State<DocumentViewerPage> {
  Map<Object?, Object?>? _data;
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('loadDocumentPreview', {'path': widget.file.path});
    if (!mounted) return;
    if (res == null || res['ok'] == false) {
      setState(() { _loading = false; _error = (res?['error'] as String?) ?? 'Preview failed.'; });
    } else {
      setState(() { _loading = false; _data = res; });
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final kind = (_data?['kind'] as String?) ?? '';
    return Scaffold(
      backgroundColor: c.canvas,
      body: SafeArea(
        child: Column(
          children: [
            LuxTopBar(
              title: widget.file.name,
              subtitle: '${widget.file.extension.toUpperCase()}  ·  ${LuxFormat.bytes(widget.file.sizeBytes)}',
              onBack: () => Navigator.pop(context),
              actions: [
                LuxCircleButton(icon: Icons.open_in_new_rounded, tooltip: 'Open with', onTap: () => NativeBridge.instance.invoke('openWith', {'path': widget.file.path})),
              ],
            ),
            Expanded(
              child: _loading
                  ? const LuxSkeletonList(rows: 7)
                  : _error != null
                      ? LuxEmptyState(icon: Icons.description_outlined, title: 'Preview Unavailable', subtitle: _error!, actionLabel: 'Open With', onAction: () => NativeBridge.instance.invoke('openWith', {'path': widget.file.path}))
                      : kind == 'APK'
                          ? _buildApk(c)
                          : kind == 'TABLE'
                              ? _buildTable(c)
                              : kind == 'UNSUPPORTED'
                                  ? LuxEmptyState(icon: Icons.insert_drive_file_outlined, title: '${_data?['extension'] ?? 'File'} unsupported', subtitle: (_data?['message'] as String?) ?? '', actionLabel: 'Open With', onAction: () => NativeBridge.instance.invoke('openWith', {'path': widget.file.path}))
                                  : ListView(
                                      padding: const EdgeInsets.all(18),
                                      children: [
                                        LuxCard(
                                          padding: const EdgeInsets.all(16),
                                          child: SelectableText(
                                            (_data?['text'] as String?) ?? '',
                                            style: TextStyle(fontFamily: kind == 'JSON' || kind == 'XML' || kind == 'SQL' ? 'monospace' : null, fontSize: 13.5, height: 1.45, color: c.inkPrimary),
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

  Widget _buildApk(LuxColors c) {
    final perms = ((_data?['permissions'] as List?) ?? []).cast<String>();
    return ListView(
      padding: const EdgeInsets.all(18),
      children: [
        LuxCard(
          padding: const EdgeInsets.all(18),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Icon(Icons.android_rounded, size: 36, color: c.teal),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text((_data?['appName'] as String?) ?? 'APK', style: Theme.of(context).textTheme.titleLarge),
                        Text((_data?['packageName'] as String?) ?? '', style: TextStyle(fontSize: 12, color: c.inkSecondary)),
                      ],
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 12),
              Text('Version: ${_data?['versionName']} (${_data?['versionCode']})'),
              Text('SDK: min ${_data?['minSdk']} · target ${_data?['targetSdk']}'),
              Text('Size: ${LuxFormat.bytes((_data?['sizeBytes'] as num?)?.toInt() ?? 0)}'),
              const SizedBox(height: 14),
              SizedBox(
                width: double.infinity,
                child: FilledButton(
                  onPressed: () async {
                    final r = await NativeBridge.instance.invoke<Map<Object?, Object?>>('installApk', {'path': widget.file.path});
                    if (mounted && r != null && r['ok'] == false) showLuxToast(context, (r['error'] as String?) ?? 'Install failed');
                  },
                  child: const Text('Install APK'),
                ),
              ),
            ],
          ),
        ),
        if (perms.isNotEmpty) ...[
          const SizedBox(height: 14),
          LuxCard(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('Permissions (${perms.length})', style: Theme.of(context).textTheme.titleMedium),
                const SizedBox(height: 8),
                ...perms.map((p) => Padding(
                  padding: const EdgeInsets.symmetric(vertical: 2),
                  child: Text(p.split('.').last, style: TextStyle(fontFamily: 'monospace', fontSize: 11.5, color: c.inkSecondary)),
                )),
              ],
            ),
          ),
        ],
      ],
    );
  }

  Widget _buildTable(LuxColors c) {
    final rows = ((_data?['rows'] as List?) ?? []).map((r) => (r as List).map((e) => e.toString()).toList()).toList();
    if (rows.isEmpty) return const LuxEmptyState(icon: Icons.table_chart_outlined, title: 'Empty CSV', subtitle: 'No rows found.');
    return SingleChildScrollView(
      scrollDirection: Axis.horizontal,
      padding: const EdgeInsets.all(16),
      child: SingleChildScrollView(
        child: DataTable(
          columns: rows.first.map((h) => DataColumn(label: Text(h, style: const TextStyle(fontWeight: FontWeight.w600)))).toList(),
          rows: rows.skip(1).take(120).map((r) => DataRow(
            cells: List.generate(rows.first.length, (i) => DataCell(Text(i < r.length ? r[i] : ''))),
          )).toList(),
        ),
      ),
    );
  }
}

class ArchiveViewerPage extends StatefulWidget {
  const ArchiveViewerPage({super.key, required this.file});
  final LuxFile file;

  @override
  State<ArchiveViewerPage> createState() => _ArchiveViewerPageState();
}

class _ArchiveViewerPageState extends State<ArchiveViewerPage> {
  List<Map<Object?, Object?>> _entries = [];
  bool _loading = true;
  bool _extracting = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('listArchive', {'path': widget.file.path});
    if (!mounted) return;
    if (res == null || res['ok'] == false) {
      setState(() { _loading = false; _error = (res?['error'] as String?) ?? 'Cannot read archive.'; });
    } else {
      setState(() { _loading = false; _entries = ((res['entries'] as List?) ?? []).cast<Map<Object?, Object?>>(); });
    }
  }

  Future<void> _extractAll() async {
    setState(() => _extracting = true);
    final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('extractArchive', {'path': widget.file.path});
    if (!mounted) return;
    setState(() => _extracting = false);
    if (res != null && res['ok'] == true) {
      showLuxToast(context, 'Extracted ${res['count']} file(s)');
    } else {
      showLuxToast(context, (res?['error'] as String?) ?? 'Extraction failed');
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
              title: widget.file.name,
              subtitle: '${_entries.length} entries  ·  ${LuxFormat.bytes(widget.file.sizeBytes)}',
              onBack: () => Navigator.pop(context),
              actions: [
                if (_error == null && !_loading)
                  FilledButton(
                    onPressed: _extracting ? null : _extractAll,
                    child: Text(_extracting ? 'Extracting...' : 'Extract'),
                  ),
              ],
            ),
            Expanded(
              child: _loading
                  ? const LuxSkeletonList(rows: 7)
                  : _error != null
                      ? LuxEmptyState(icon: Icons.folder_zip_outlined, title: 'Archive Unsupported', subtitle: _error!, actionLabel: 'Open With', onAction: () => NativeBridge.instance.invoke('openWith', {'path': widget.file.path}))
                      : ListView(
                          padding: const EdgeInsets.all(18),
                          children: [
                            LuxCard(
                              child: Column(
                                children: List.generate(_entries.length, (i) {
                                  final e = _entries[i];
                                  final isDir = (e['isDirectory'] as bool?) ?? false;
                                  return ListTile(
                                    leading: Icon(isDir ? Icons.folder_rounded : Icons.insert_drive_file_outlined, color: isDir ? c.cobalt : c.slate),
                                    title: Text((e['name'] as String?) ?? '', maxLines: 1, overflow: TextOverflow.ellipsis),
                                    subtitle: Text(isDir ? 'Folder' : LuxFormat.bytes((e['sizeBytes'] as num?)?.toInt() ?? 0), style: TextStyle(fontSize: 12, color: c.inkSecondary)),
                                  );
                                }),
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
