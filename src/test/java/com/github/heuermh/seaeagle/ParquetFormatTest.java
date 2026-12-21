/*
 * The authors of this file license it to you under the
 * Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.  You
 * may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package com.github.heuermh.seaeagle;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import org.junit.Test;
import software.amazon.awssdk.services.athena.model.ColumnInfo;
import software.amazon.awssdk.services.athena.model.Datum;
import software.amazon.awssdk.services.athena.model.Row;

/**
 * Parquet format tests.
 */
public class ParquetFormatTest {

    @Test
    public void timestampDateAndBinaryValues() throws Exception {
        Path resultsPath = Files.createTempFile("sea-eagle-test", ".parquet");
        Files.delete(resultsPath);
        try {
            List<ColumnInfo> columns = List.of(
                ColumnInfo.builder().name("id").type("bigint").build(),
                ColumnInfo.builder().name("created_at").type("timestamp").build(),
                ColumnInfo.builder().name("event_date").type("date").build(),
                ColumnInfo.builder().name("payload").type("binary").build()
            );
            try (ParquetFormat format = new ParquetFormat(resultsPath)) {
                format.columns(columns);
                format.rows(columns, List.of(Row.builder().data(List.of(
                    Datum.builder().varCharValue("1").build(),
                    Datum.builder().varCharValue("2024-02-13 12:34:56.789").build(),
                    Datum.builder().varCharValue("2024-02-13").build(),
                    Datum.builder().varCharValue("aGk=").build()
                )).build()));
                format.complete();
            }
            assertTrue(Files.exists(resultsPath));

            try (Connection connection = DriverManager.getConnection("jdbc:duckdb:");
                Statement statement = connection.createStatement();
                ResultSet rs = statement.executeQuery("SELECT id, created_at, event_date, payload FROM read_parquet('" + resultsPath + "')")) {
                assertTrue(rs.next());
                assertEquals(1L, rs.getLong(1));
                assertEquals("2024-02-13 12:34:56.789", rs.getTimestamp(2).toString());
                assertEquals("2024-02-13", rs.getDate(3).toString());
                assertEquals("hi", new String(rs.getBytes(4), java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        finally {
            Files.deleteIfExists(resultsPath);
        }
    }
}
