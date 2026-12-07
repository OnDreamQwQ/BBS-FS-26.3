package mchorse.bbs_mod.forms.renderers.utils;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.WeakHashMap;
import java.util.Map;
import java.util.Set;

public class MatrixCache
{
    private static final MatrixCacheEntry DISCARDING = new MatrixCacheEntry(null, null);

    private Map<String, MatrixCacheEntry> entries = new WeakHashMap<>();

    public void clear()
    {
        this.entries.clear();
    }

    public boolean has(String path)
    {
        return this.entries.containsKey(path);
    }

    public MatrixCacheEntry get(String path)
    {
        return this.entries.getOrDefault(path, DISCARDING);
    }

    public void put(String path, Matrix4f matrix, Matrix4f origin)
    {
        this.entries.put(path, new MatrixCacheEntry(matrix, origin));
    }

    public void put(String path, Matrix4f matrix, Matrix4f origin, Vector3f evaluatedRotation)
    {
        this.entries.put(path, new MatrixCacheEntry(matrix, origin, evaluatedRotation));
    }

    public Set<String> keySet()
    {
        return this.entries.keySet();
    }

    public Iterable<Map.Entry<String, MatrixCacheEntry>> entrySet()
    {
        return this.entries.entrySet();
    }
}