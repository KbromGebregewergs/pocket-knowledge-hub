package com.example.myapplication.util;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * Local JVM unit tests for CSV parsing and internal attachment filename helpers.
 */
public class KnowledgeHubUnitTest {

    @Test
    public void parseCsv_handlesQuotedCommasAndEscapedQuotes() {
        String csv = "title,category,tags,summary,details,attachmentPath,isPinned,reviewCount,updatedAt\n"
                + "\"Room, Sync\",\"Android\",\"db,offline\",\"Summary with \"\"quotes\"\"\",\"Line 1\nLine 2\",\"\",true,3,1700000000000\n";

        List<List<String>> rows = ExportImportHelper.parseCsv(csv);
        assertEquals(2, rows.size());
        assertEquals("Room, Sync", rows.get(1).get(0));
        assertEquals("Summary with \"quotes\"", rows.get(1).get(3));
        assertEquals("Line 1\nLine 2", rows.get(1).get(4));
        assertEquals("true", rows.get(1).get(6));
    }

    @Test
    public void getDisplayName_stripsTimestampPrefix() {
        assertEquals("notes.pdf", FileStorageHelper.getDisplayName("/data/user/0/app/files/attachments/1733800000_notes.pdf"));
        assertEquals("", FileStorageHelper.getDisplayName(null));
        assertEquals("", FileStorageHelper.getDisplayName(""));
    }
}
