"""Generate one concrete CRUD example with a permission and starter test."""
from pathlib import Path
import argparse
import os
import re
import subprocess

os.chdir(Path(__file__).resolve().parents[1])
parser = argparse.ArgumentParser()
parser.add_argument("name")
parser.add_argument("--no-migration", action="store_true")
options = parser.parse_args()
name = options.name
if not re.fullmatch("[a-z][a-z0-9]{1,39}", name) or name in {"class","enum","package","int","new","long","default","interface","switch","this","for","do","return","case","import","void","public","private","boolean","true","false","null","role","user","auth","permission"}:
    raise SystemExit("Use a lowercase singular Java identifier")
app, = Path("src/main/java").rglob("SkeletonApplication.java")
package = re.search(r"package ([\w.]+);", app.read_text()).group(1)
model = name.capitalize()
files = {}


def add(path, code, kind="main"):
    target = Path("src", kind, "java", package.replace(".", "/"), path.replace("Item", model) + ".java")
    namespace = package + "." + str(Path(path).parent).replace("/", ".")
    files[target] = "package " + namespace + ";\n" + code.replace("BASE.", package + ".").replace("Item", model).replace("item", name)


add("entity/Item", """import BASE.common.persistence.BaseEntity;
import jakarta.persistence.*;
@Entity @Table(name="items") public class Item extends BaseEntity {
@Column(nullable=false,length=120) private String name;
protected Item(){}
public Item(String name){this.name=name;}
public String getName(){return name;}
public void rename(String name){this.name=name;}
}""")
add("repository/ItemRepository", """import BASE.entity.Item;
public interface ItemRepository extends org.springframework.data.jpa.repository.JpaRepository<Item,java.util.UUID>{}""")
for action in ["Create", "Update"]:
    add("dto/"+name+"/"+action+"ItemRequest", "import jakarta.validation.constraints.*;\npublic record "+action+"ItemRequest(@NotBlank @Size(max=120) String name){}")
add("dto/"+name+"/ItemResponse", "public record ItemResponse(java.util.UUID id,String name){}")
add("mapper/ItemMapper", """import BASE.entity.Item;
import BASE.dto.item.ItemResponse;
public final class ItemMapper{
private ItemMapper(){}
public static ItemResponse map(Item entity){return new ItemResponse(entity.getId(),entity.getName());}
}""")
add("service/ItemService", """import BASE.entity.Item;
import BASE.dto.item.*;
import BASE.mapper.ItemMapper;
import BASE.repository.ItemRepository;
import BASE.common.exception.Problem;
import BASE.common.response.PageData;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
@org.springframework.stereotype.Service @Transactional
@org.springframework.security.access.prepost.PreAuthorize("hasAuthority('items:manage')")
public class ItemService {
private final ItemRepository repo;
public ItemService(ItemRepository repo){this.repo=repo;}
private Item find(UUID id){return repo.findById(id).orElseThrow(Problem::missing);}
public ItemResponse get(UUID id){return ItemMapper.map(find(id));}
public PageData<ItemResponse> list(int page,int perPage){if(page<0||page>100000||perPage<1||perPage>100)throw Problem.invalid();return PageData.from(repo.findAll(PageRequest.of(page,perPage,org.springframework.data.domain.Sort.by("id"))).map(ItemMapper::map));}
public ItemResponse create(CreateItemRequest r){return ItemMapper.map(repo.save(new Item(r.name())));}
public ItemResponse update(UUID id,UpdateItemRequest r){var entity=find(id);entity.rename(r.name());return ItemMapper.map(entity);}
public void delete(UUID id){repo.delete(find(id));}
}""")
add("controller/ItemController", """import BASE.service.ItemService;
import BASE.dto.item.*;
import BASE.common.response.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.UUID;
import jakarta.validation.Valid;
@RestController @RequestMapping("/api/v1/items")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearer")
public class ItemController{
private final ItemService service;
public ItemController(ItemService service){this.service=service;}
@GetMapping public ApiResponse<PageData<ItemResponse>> list(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int perPage){return ApiResponse.ok(service.list(page,perPage));}
@GetMapping("/{id}") public ApiResponse<ItemResponse> get(@PathVariable UUID id){return ApiResponse.ok(service.get(id));}
@PostMapping @ResponseStatus(HttpStatus.CREATED) public ApiResponse<ItemResponse> create(@Valid @RequestBody CreateItemRequest r){return ApiResponse.ok(service.create(r));}
@PutMapping("/{id}") public ApiResponse<ItemResponse> update(@PathVariable UUID id,@Valid @RequestBody UpdateItemRequest r){return ApiResponse.ok(service.update(id,r));}
@DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable UUID id){service.delete(id);}
}""")
add("service/ItemServiceTest", """import BASE.repository.ItemRepository;
import BASE.entity.Item;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.assertThat;
class ItemServiceTest{
@Test void readsName(){var repo=mock(ItemRepository.class);var id=java.util.UUID.randomUUID();when(repo.findById(id)).thenReturn(java.util.Optional.of(new Item("Example")));assertThat(new ItemService(repo).get(id).name()).isEqualTo("Example");}
}""","test")
if not options.no_migration:
    migrations = Path("src/main/resources/db/migration")
    version = max(int(p.name.split("__")[0][1:]) for p in migrations.glob("V*__*.sql")) + 1
    files[migrations / f"V{version}__create_{name}s.sql"] = f"""CREATE TABLE {name}s (
 id UUID PRIMARY KEY, name VARCHAR(120) NOT NULL, created_at TIMESTAMPTZ NOT NULL,
 updated_at TIMESTAMPTZ NOT NULL, version BIGINT NOT NULL DEFAULT 0
);
INSERT INTO permissions(id,name) VALUES(gen_random_uuid(),'{name}s:manage');
INSERT INTO role_permissions(role_id,permission_id)
SELECT r.id,p.id FROM roles r CROSS JOIN permissions p WHERE r.name='SUPER_ADMIN' AND p.name='{name}s:manage';"""
for file in files:
    if file.exists() or file.is_symlink():
        raise SystemExit(f"Refusing to overwrite {file}")
for file, text in files.items():
    file.parent.mkdir(parents=True,exist_ok=True)
    with file.open("x") as f:
        f.write(text + "\n")
subprocess.run(["mvnw.cmd" if os.name=="nt" else "./mvnw", "-q", "spotless:apply",
                "-DspotlessFiles=" + ",".join(str(p.resolve()) for p in files if p.suffix==".java")],check=True)
