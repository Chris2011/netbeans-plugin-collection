<?php
// NetBeans FTP Client - one-shot helper to pack/unpack archives on the server.
// Uploaded with a random name, answers exactly one request (secured by a one-time token)
// and deletes itself afterwards. It refuses to work if it is older than 10 minutes.
@set_time_limit(0);
@ignore_user_abort(true);
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');

const NBFTP_TOKEN = '@@TOKEN@@';
const NBFTP_PREFIX = '.nbftp-';

function nbftp_out($ok, $message)
{
    @unlink(__FILE__);
    $flags = JSON_UNESCAPED_UNICODE | (defined('JSON_INVALID_UTF8_SUBSTITUTE') ? JSON_INVALID_UTF8_SUBSTITUTE : 0);
    echo json_encode(array('ok' => $ok, 'message' => (string) $message), $flags);
    exit;
}

function nbftp_skip($name)
{
    return $name === '.' || $name === '..' || strpos($name, NBFTP_PREFIX) === 0;
}

function nbftp_add_zip($zip, $dir, $rel)
{
    $path = $dir . '/' . $rel;
    if (is_dir($path) && !is_link($path)) {
        $zip->addEmptyDir($rel);
        foreach (scandir($path) as $child) {
            if (!nbftp_skip($child)) {
                nbftp_add_zip($zip, $dir, $rel . '/' . $child);
            }
        }
    } elseif (is_file($path)) {
        $zip->addFile($path, $rel);
    }
}

function nbftp_add_tar($tar, $dir, $rel)
{
    $path = $dir . '/' . $rel;
    if (is_dir($path) && !is_link($path)) {
        $tar->addEmptyDir($rel);
        foreach (scandir($path) as $child) {
            if (!nbftp_skip($child)) {
                nbftp_add_tar($tar, $dir, $rel . '/' . $child);
            }
        }
    } elseif (is_file($path)) {
        $tar->addFile($path, $rel);
    }
}

if (time() - filemtime(__FILE__) > 600) {
    nbftp_out(false, 'Helfer abgelaufen');
}
if (!isset($_POST['token']) || !hash_equals(NBFTP_TOKEN, (string) $_POST['token'])) {
    http_response_code(403);
    nbftp_out(false, 'Zugriff verweigert');
}

$dir = realpath(__DIR__ . '/' . (string) $_POST['dir']);
if ($dir === false || !is_dir($dir)) {
    nbftp_out(false, 'Directory not found: ' . $_POST['dir'] . ' (open_basedir or wrong server folder?)');
}
$action = isset($_POST['action']) ? (string) $_POST['action'] : '';

try {
    if ($action === 'extract') {
        $name = basename((string) $_POST['archive']);
        $file = $dir . '/' . $name;
        $lower = strtolower($name);
        if (!is_file($file)) {
            nbftp_out(false, 'Archive not found: ' . $name);
        }
        if (substr($lower, -4) === '.zip') {
            if (!class_exists('ZipArchive')) {
                nbftp_out(false, 'The PHP extension "zip" is not installed on the server');
            }
            $zip = new ZipArchive();
            $res = $zip->open($file);
            if ($res !== true) {
                nbftp_out(false, 'Cannot open ZIP archive (code ' . $res . ')');
            }
            for ($i = 0; $i < $zip->numFiles; $i++) {
                $entry = str_replace('\\', '/', $zip->getNameIndex($i));
                if ($entry === '' || $entry[0] === '/' || strpos('/' . $entry . '/', '/../') !== false) {
                    $zip->close();
                    nbftp_out(false, 'Unsafe path in the archive, not unpacked: ' . $entry);
                }
            }
            if (!$zip->extractTo($dir)) {
                $zip->close();
                nbftp_out(false, 'Unpacking failed (write permissions?)');
            }
            $zip->close();
        } elseif (preg_match('/\.(tar|tar\.gz|tgz|tar\.bz2|tbz2?)$/', $lower)) {
            if (!class_exists('PharData')) {
                nbftp_out(false, 'The PHP extension "phar" is not installed on the server');
            }
            $tar = new PharData($file);
            $tar->extractTo($dir, null, true);
        } elseif (substr($lower, -3) === '.gz') {
            if (!function_exists('gzopen')) {
                nbftp_out(false, 'The PHP extension "zlib" is not installed on the server');
            }
            $in = gzopen($file, 'rb');
            $out = fopen($dir . '/' . substr($name, 0, -3), 'wb');
            if (!$in || !$out) {
                nbftp_out(false, 'Cannot read/write the file');
            }
            while (!gzeof($in)) {
                fwrite($out, gzread($in, 1048576));
            }
            gzclose($in);
            fclose($out);
        } else {
            nbftp_out(false, 'Archive format not supported by the PHP helper: ' . $name);
        }
        nbftp_out(true, $name . ' was unpacked');
    }

    if ($action === 'compress') {
        $items = json_decode((string) $_POST['items'], true);
        $name = basename((string) $_POST['archive']);
        $format = (string) $_POST['format'];
        if (!is_array($items) || !$items) {
            nbftp_out(false, 'Nothing to pack');
        }
        if ($format === 'ZIP') {
            if (!class_exists('ZipArchive')) {
                nbftp_out(false, 'The PHP extension "zip" is not installed on the server');
            }
            $zip = new ZipArchive();
            if ($zip->open($dir . '/' . $name, ZipArchive::CREATE | ZipArchive::OVERWRITE) !== true) {
                nbftp_out(false, 'Cannot create ZIP archive (write permissions?)');
            }
            foreach ($items as $item) {
                nbftp_add_zip($zip, $dir, basename((string) $item));
            }
            if (!$zip->close()) {
                nbftp_out(false, 'Could not write ZIP archive');
            }
        } elseif ($format === 'TAR' || $format === 'TAR_GZ' || $format === 'TAR_BZ2') {
            if (!class_exists('PharData')) {
                nbftp_out(false, 'The PHP extension "phar" is not installed on the server');
            }
            $tarPath = $dir . '/' . preg_replace('/\.(gz|bz2)$/', '', $name);
            if ($format !== 'TAR' && file_exists($tarPath)) {
                nbftp_out(false, 'Zwischendatei existiert bereits: ' . basename($tarPath));
            }
            $tar = new PharData($tarPath);
            foreach ($items as $item) {
                nbftp_add_tar($tar, $dir, basename((string) $item));
            }
            if ($format !== 'TAR') {
                $tar->compress($format === 'TAR_GZ' ? Phar::GZ : Phar::BZ2);
                unset($tar);
                @unlink($tarPath);
            }
        } else {
            nbftp_out(false, 'Format not supported by the PHP helper: ' . $format);
        }
        nbftp_out(true, $name . ' was created');
    }

    nbftp_out(false, 'Unknown action');
} catch (Throwable $e) {
    nbftp_out(false, $e->getMessage());
}
