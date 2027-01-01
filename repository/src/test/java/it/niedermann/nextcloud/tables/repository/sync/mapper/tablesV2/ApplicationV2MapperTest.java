package it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV2;

import static org.junit.Assert.assertEquals;

import com.google.gson.Gson;

import org.junit.Test;

import java.util.List;

import it.niedermann.nextcloud.tables.database.model.ApplicationNode;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ContextRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ContextV2Dto;

public class ApplicationV2MapperTest {

    private final ApplicationV2Mapper mapper = new ApplicationV2Mapper();
    private final Gson gson = new Gson();

    @Test
    public void usesOrderOfThePage() {
        final var application = mapper.toEntity(gson.fromJson("""
                {"id":2,"name":"App","iconName":"rocket","description":"d","owner":"alice","ownerType":0,
                "sharing":{"48":{"share_id":48,"receiver":"bob","receiver_type":"user","receiver_display_name":"Bob","display_mode_default":2,"display_mode":2}},
                "nodes":{"2":{"id":2,"node_id":219,"node_type":0,"permissions":15},"3":{"id":3,"node_id":28,"node_type":1,"permissions":1}},
                "pages":{"2":{"content":{"2":{"order":20,"node_rel_id":2},"3":{"order":10,"node_rel_id":3}},"id":2,"page_type":"startpage"}}}
                """, ContextV2Dto.class));
        assertEquals(2L, (long) application.getRemoteId());
        assertEquals("alice", application.getOwner());
        assertEquals(List.of(new ApplicationNode(28, true, 1), new ApplicationNode(219, false, 15)), application.getNodes());

        assertEquals(new ContextRequestV2Dto("App", "rocket", "d", List.of(
                new ContextRequestV2Dto.NodeV2Dto(28, 1, 1, 10),
                new ContextRequestV2Dto.NodeV2Dto(219, 0, 15, 20))), mapper.toRequest(application));
    }

    /// PHP encodes empty maps as lists
    @Test
    public void readsEmptyApplications() {
        final var application = mapper.toEntity(gson.fromJson("""
                {"id":3,"name":"App","iconName":"rocket","sharing":[],"nodes":[],"pages":{"2":{"content":[],"id":2,"page_type":"startpage"}}}
                """, ContextV2Dto.class));
        assertEquals(List.of(), application.getNodes());
        assertEquals("", application.getDescription());
    }
}
